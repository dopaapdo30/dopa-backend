package com.portafolio.saasventas.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.portafolio.saasventas.entity.Venta;
import com.portafolio.saasventas.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SunatTransaccionService {

    private final VentaRepository ventaRepository;

    // Límite configurable de intentos y escala de espera en minutos (5m, 15m, 30m, 1h, 2h, 4h, 6h)
    public static final int MAX_INTENTOS = 8;
    public static final int[] ESPERAS_MINUTOS = {5, 15, 30, 60, 120, 240, 360};

    public SunatTransaccionService(VentaRepository ventaRepository) {
        this.ventaRepository = ventaRepository;
    }

    // 1. Reclamo rápido para el hilo asíncrono
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean reclamarVentaAsync(UUID id) {
        return ventaRepository.reclamarVentaAtomo(id) == 1;
    }

    // 2A. Guardado EXITO: Cuando la SUNAT o Nubefact acepta la factura
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void guardarExitoSunat(UUID id, JsonNode json) {
        Venta venta = ventaRepository.findById(id).orElseThrow();
                
        if (!"ENVIANDO".equals(venta.getEstadoSunat())) return; 
        
        venta.setEstadoSunat("ACEPTADO");
        venta.setHashSunat(json.path("hash_cpe").asText(null));
        venta.setPdfUrl(json.path("enlace_del_pdf").asText(null));
        venta.setXmlUrl(json.path("enlace_del_xml").asText(null));
        venta.setMensajeSunat(json.path("sunat_description").asText("Aceptado"));
        venta.setFechaEnvioInicio(null);
        venta.setProximoIntentoEnvio(null); 
        ventaRepository.save(venta);
    }

    // 2B. Guardado FALLO: Distingue entre fallos temporales (red) y definitivos (datos)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void procesarFallo(UUID id, String mensajeError, boolean esErrorDeDatos4xx) {
        Venta venta = ventaRepository.findById(id).orElseThrow();
        if (!"ENVIANDO".equals(venta.getEstadoSunat())) return;

        int intentosActuales = venta.getIntentosEnvio() != null ? venta.getIntentosEnvio() : 1;

        if (esErrorDeDatos4xx || intentosActuales >= MAX_INTENTOS) {
            // Muere permanentemente. El Cron ya no la buscará.
            venta.setEstadoSunat("ERROR"); 
            venta.setMensajeSunat(esErrorDeDatos4xx ? "Rechazo SUNAT/Datos: " + mensajeError : "Máximo de " + MAX_INTENTOS + " intentos alcanzado. Error final: " + mensajeError);
            venta.setProximoIntentoEnvio(null);
        } else {
            // Regresa a PENDIENTE pero con tiempo de espera calculado
            venta.setEstadoSunat("PENDIENTE"); 
            venta.setMensajeSunat("Fallo temporal (Intento " + intentosActuales + "/" + MAX_INTENTOS + "): " + mensajeError);
            
            // Calcula la espera
            int indiceEspera = Math.min(intentosActuales - 1, ESPERAS_MINUTOS.length - 1);
            venta.setProximoIntentoEnvio(java.time.LocalDateTime.now().plusMinutes(ESPERAS_MINUTOS[indiceEspera]));
        }
        
        venta.setFechaEnvioInicio(null); // Limpia el candado temporal
        ventaRepository.save(venta);
    }

    // 3. Reclamo atómico por lotes para el Cron
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<Venta> reclamarLoteCronSeguro(int limit) {
        java.time.LocalDateTime ahora = java.time.LocalDateTime.now();
        java.time.LocalDateTime limiteTiempo = ahora.minusMinutes(5);
        
        List<UUID> ids = ventaRepository.buscarIdsParaCronConBloqueo(ahora, limiteTiempo, limit);
        
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        ventaRepository.marcarLoteEnviando(ids);
        return ventaRepository.findAllById(ids);
    }
    
    // 4. Lectura pura sin bloquear tablas
    @Transactional(readOnly = true)
    public Venta obtenerVentaSoloLectura(UUID id) {
        return ventaRepository.findById(id).orElse(null);
    }
    
    // 5. Método de rescate para el futuro (Tarea T8): Devolver de ERROR a PENDIENTE manual
    @Transactional
    public void revertirErrorAPendiente(UUID id) {
        Venta venta = ventaRepository.findById(id).orElseThrow();
        venta.setEstadoSunat("PENDIENTE");
        venta.setIntentosEnvio(0);
        venta.setProximoIntentoEnvio(null);
        venta.setMensajeSunat("Reintento manual activado.");
        ventaRepository.save(venta);
    }
}
