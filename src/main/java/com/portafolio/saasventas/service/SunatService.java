package com.portafolio.saasventas.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.portafolio.saasventas.entity.DetalleVenta;
import com.portafolio.saasventas.entity.Venta;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

@Slf4j
@Service
public class SunatService {

    @Value("${NUBEFACT_TOKEN:CAMBIAR}")
    private String tokenNubefact;

    private final String URL_NUBEFACT = "https://api.nubefact.com/api/v1/70eeffde-c3bd-45d8-9463-832cde030fd2";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final SunatTransaccionService sunatTransaccionService;

    public SunatService(ObjectMapper objectMapper, SunatTransaccionService sunatTransaccionService) {
        this.objectMapper = objectMapper;
        this.sunatTransaccionService = sunatTransaccionService;
        
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Async
    public void enviarComprobanteASunat(UUID ventaId) {
        // (a) Reclamar atómicamente la venta
        if (!sunatTransaccionService.reclamarVentaAsync(ventaId)) {
            log.warn("Venta {} ignorada. Hilo Async no pudo reclamarla (Ya la tomó el Cron u otro Hilo).", ventaId);
            return; 
        }

        // Leer datos rápido para armar el JSON
        Venta venta = sunatTransaccionService.obtenerVentaSoloLectura(ventaId);
        if (venta == null || "TICKET".equals(venta.getSerieCorrelativo())) return;

        // (b) Llamar a Nubefact (SIN TRANSACCIÓN en BD)
        try {
            ObjectNode payload = construirPayloadNubefact(venta);
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Token token=\"" + tokenNubefact + "\"");
            headers.set("Content-Type", "application/json");

            HttpEntity<String> requestEntity = new HttpEntity<>(payload.toString(), headers);

            log.info("Hilo Async: Enviando comprobante {} a SUNAT...", venta.getSerieCorrelativo());
            ResponseEntity<String> response = restTemplate.exchange(URL_NUBEFACT, HttpMethod.POST, requestEntity, String.class);

            JsonNode jsonResponse = objectMapper.readTree(response.getBody());
            
            // (c) Guardar resultado EXITO
            sunatTransaccionService.guardarExitoSunat(ventaId, jsonResponse);
            log.info("Hilo Async: Comprobante {} ACEPTADO por SUNAT", venta.getSerieCorrelativo());

        } catch (HttpClientErrorException e) {
            log.error("Rechazo de SUNAT (Datos/4xx) para {}: {}", venta.getSerieCorrelativo(), e.getResponseBodyAsString());
            // TRUE indica que es un error de datos irrecuperable, va directo a ERROR
            sunatTransaccionService.procesarFallo(ventaId, e.getResponseBodyAsString(), true);
        } catch (Exception e) {
            log.warn("Error de red o servidor (5xx) enviando {}. Entrando a lógica de reintentos.", venta.getSerieCorrelativo());
            // FALSE indica que es temporal, calcula tiempo de espera y vuelve a PENDIENTE
            sunatTransaccionService.procesarFallo(ventaId, e.getMessage(), false);
        }
    }

    // 🔥 Método para que el Cron reintente (Igual al de arriba pero Síncrono y recibiendo el objeto)
    public void enviarSincronoParaCron(Venta venta) {
        try {
            ObjectNode payload = construirPayloadNubefact(venta);
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Token token=\"" + tokenNubefact + "\"");
            headers.set("Content-Type", "application/json");

            HttpEntity<String> requestEntity = new HttpEntity<>(payload.toString(), headers);
            ResponseEntity<String> response = restTemplate.exchange(URL_NUBEFACT, HttpMethod.POST, requestEntity, String.class);

            JsonNode jsonResponse = objectMapper.readTree(response.getBody());
            
            // ÉXITO
            sunatTransaccionService.guardarExitoSunat(venta.getId(), jsonResponse);

        } catch (HttpClientErrorException e) {
            // ERROR DE DATOS (Va a estado ERROR definitivo)
            sunatTransaccionService.procesarFallo(venta.getId(), e.getResponseBodyAsString(), true);
        } catch (Exception e) {
            // FALLO DE RED (Suma intento y calcula siguiente espera)
            sunatTransaccionService.procesarFallo(venta.getId(), e.getMessage(), false);
        }
    }

    // Método de consulta previa para el Cron (Se mantiene igual)
    public JsonNode consultarComprobanteEnNubefact(Venta venta) {
        try {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("operacion", "consultar_comprobante");
            payload.put("tipo_de_comprobante", venta.getTipoComprobante().equalsIgnoreCase("FACTURA") ? 1 : 2);
            
            String[] partes = venta.getSerieCorrelativo().split("-");
            payload.put("serie", partes[0]);
            payload.put("numero", Integer.parseInt(partes[1]));

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Token token=\"" + tokenNubefact + "\"");
            headers.set("Content-Type", "application/json");

            HttpEntity<String> request = new HttpEntity<>(payload.toString(), headers);
            ResponseEntity<String> response = restTemplate.exchange(URL_NUBEFACT, HttpMethod.POST, request, String.class);
            
            return objectMapper.readTree(response.getBody());
        } catch (Exception e) {
            return null;
        }
    }

    private ObjectNode construirPayloadNubefact(Venta venta) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("operacion", "generar_comprobante");
        
        int tipoDeComprobante = venta.getTipoComprobante().equalsIgnoreCase("FACTURA") ? 1 : 2;
        root.put("tipo_de_comprobante", tipoDeComprobante);
        
        String[] partesSerie = venta.getSerieCorrelativo().split("-");
        root.put("serie", partesSerie[0]);
        root.put("numero", Integer.parseInt(partesSerie[1])); 
        
        root.put("sunat_transaction", 1); 
        int tipoDocCliente = tipoDeComprobante == 1 ? 6 : 1; 
        root.put("cliente_tipo_de_documento", tipoDocCliente);
        root.put("cliente_numero_de_documento", venta.getDocumentoCliente());
        root.put("cliente_denominacion", venta.getNombreCliente());
        root.put("cliente_direccion", venta.getDireccionEntrega() != null ? venta.getDireccionEntrega() : "Lima");
        root.put("cliente_email", "");
        
        root.put("fecha_de_emision", venta.getFechaVenta().toLocalDate().toString());
        root.put("moneda", 1); 
        root.put("porcentaje_de_igv", 18.00);
        root.put("total_gravada", venta.getOpGravadas());
        root.put("total_igv", venta.getIgv());
        root.put("total", venta.getTotal());
        root.put("enviar_automaticamente_a_la_sunat", true);
        root.put("enviar_automaticamente_al_cliente", false);

        ArrayNode items = root.putArray("items");
        for (DetalleVenta detalle : venta.getDetalles()) {
            ObjectNode item = items.addObject();
            item.put("unidad_de_medida", "NIU"); 
            item.put("codigo", detalle.getProducto().getId().toString().substring(0, 8)); 
            item.put("descripcion", detalle.getProducto().getNombre());
            item.put("cantidad", detalle.getCantidad());
            item.put("valor_unitario", detalle.getPrecioUnitario().divide(new java.math.BigDecimal("1.18"), 2, java.math.RoundingMode.HALF_UP));
            item.put("precio_unitario", detalle.getPrecioUnitario());
            item.put("subtotal", detalle.getSubtotal().divide(new java.math.BigDecimal("1.18"), 2, java.math.RoundingMode.HALF_UP));
            item.put("tipo_de_igv", 1); 
            item.put("igv", detalle.getSubtotal().subtract(detalle.getSubtotal().divide(new java.math.BigDecimal("1.18"), 2, java.math.RoundingMode.HALF_UP)));
            item.put("total", detalle.getSubtotal());
            item.put("anticipo_regularizacion", false);
        }
        return root;
    }
}
