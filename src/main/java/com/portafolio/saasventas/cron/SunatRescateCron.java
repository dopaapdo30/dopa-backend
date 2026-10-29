package com.portafolio.saasventas.cron;

import com.fasterxml.jackson.databind.JsonNode;
import com.portafolio.saasventas.entity.Venta;
import com.portafolio.saasventas.service.SunatService;
import com.portafolio.saasventas.service.SunatTransaccionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.List;

@Slf4j
@Component
public class SunatRescateCron {

    private final SunatService sunatService;
    private final SunatTransaccionService sunatTransaccionService;

    public SunatRescateCron(SunatService sunatService, SunatTransaccionService sunatTransaccionService) {
        this.sunatService = sunatService;
        this.sunatTransaccionService = sunatTransaccionService;
    }

    @Scheduled(cron = "0 * * * * *") // Se ejecuta al inicio de cada minuto
    public void reintentarComprobantesPendientes() {
        // 1. Bloquear y reclamar lote de 50 ventas (Transacción corta)
        List<Venta> lote = sunatTransaccionService.reclamarLoteCronSeguro(50);
        
        if (lote.isEmpty()) {
            return; // No hay ventas atrapadas
        }

        // 2. Procesar fuera de transacción de base de datos
        for (Venta venta : lote) {
            if ("TICKET".equals(venta.getSerieCorrelativo())) {
                // Los tickets no van a SUNAT. Revertimos a PENDIENTE limpiando el candado y los intentos.
                sunatTransaccionService.revertirErrorAPendiente(venta.getId());
                continue;
            }

            log.info("CRON: Rescatando comprobante atrapado {}", venta.getSerieCorrelativo());
            
            // Regla 4 de tu revisor: Consultar primero a Nubefact si ya existe
            JsonNode consulta = sunatService.consultarComprobanteEnNubefact(venta);
            
            if (consulta != null && consulta.has("enlace_del_pdf") && !consulta.path("enlace_del_pdf").asText("").isEmpty()) {
                log.info("CRON: {} ya existía en SUNAT. Sincronizando BD...", venta.getSerieCorrelativo());
                
                // 🔥 Cambiado al nuevo método de ÉXITO
                sunatTransaccionService.guardarExitoSunat(venta.getId(), consulta);
            } else {
                log.info("CRON: {} no existe en SUNAT. Reenviando payload síncrono...", venta.getSerieCorrelativo());
                sunatService.enviarSincronoParaCron(venta); 
            }
        }
    }
}
