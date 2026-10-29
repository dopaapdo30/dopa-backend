package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.entity.DetalleVenta;
import com.portafolio.saasventas.entity.Venta;
import com.portafolio.saasventas.service.HojaRutaPdfService; 
import com.portafolio.saasventas.service.VentaService;
import com.portafolio.saasventas.service.SunatService; // 🔥 IMPORT DEL NUEVO SERVICIO
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import org.springframework.http.HttpHeaders; 
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType; 
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder; 
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/ventas")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class VentaController {

    private final VentaService ventaService;
    private final HojaRutaPdfService hojaRutaPdfService; 
    private final SunatService sunatService; // 🔥 INYECCIÓN DE SUNAT

    public VentaController(VentaService ventaService, HojaRutaPdfService hojaRutaPdfService, SunatService sunatService) { 
        this.ventaService = ventaService;
        this.hojaRutaPdfService = hojaRutaPdfService;
        this.sunatService = sunatService; // 🔥 ASIGNACIÓN
    }

    @PostMapping
    public ResponseEntity<?> crearVenta(
            @Valid @RequestBody VentaRequestDTO request, 
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            if (request.getEmpresaId() == null || !request.getEmpresaId().toString().equals(tokenEmpresaId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Alerta de Seguridad: ID de empresa inválido o intento de manipulación de tenant."));
            }

            Venta nuevaVenta = ventaService.procesarVenta(request, UUID.fromString(tokenEmpresaId));
            
            // 🔥 LANZAMOS EL HILO SECUNDARIO A SUNAT (El cajero no espera)
            sunatService.enviarComprobanteASunat(nuevaVenta.getId());
            
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevaVenta);
            
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<?> listarVentasPorEmpresa(
            @PathVariable UUID empresaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver las ventas de esta empresa."));
        }

        List<Venta> ventas = ventaService.listarVentasPorEmpresa(empresaId);
        return ResponseEntity.ok(ventas);
    }

    @GetMapping("/empresa/{empresaId}/preventa/{codigo}")
    public ResponseEntity<?> buscarPreventa(
            @PathVariable UUID empresaId, 
            @PathVariable String codigo,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: Intento de acceso a preventas ajenas bloqueado."));
        }

        try {
            Venta preventa = ventaService.buscarPreventaPorCodigo(codigo, empresaId);
            return ResponseEntity.ok(preventa);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{ventaId}/cobrar")
    public ResponseEntity<?> cobrarPreventa(
            @PathVariable UUID ventaId, 
            @Valid @RequestBody VentaRequestDTO request, 
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            Venta ventaCobrada = ventaService.cobrarPreventa(ventaId, request, UUID.fromString(tokenEmpresaId));
            
            // 🔥 LANZAMOS EL HILO SECUNDARIO A SUNAT (El cajero no espera)
            sunatService.enviarComprobanteASunat(ventaCobrada.getId());
            
            return ResponseEntity.ok(ventaCobrada);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{ventaId}/anular")
    public ResponseEntity<?> anularVenta(
            @PathVariable UUID ventaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            Venta ventaAnulada = ventaService.anularVenta(ventaId, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.ok(ventaAnulada);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/hoja-ruta/pdf")
    public ResponseEntity<byte[]> descargarHojaRutaPdf(
            @RequestParam(required = false) String fechaInicio,
            @RequestParam(required = false) String fechaFin,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();
        UUID empresaId = UUID.fromString(tokenEmpresaId);
        
        byte[] pdfBytes = hojaRutaPdfService.generarPdf(empresaId, fechaInicio, fechaFin, actor);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "Hoja_Ruta_Logistica.pdf");
        
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }

    @GetMapping("/empresa/{empresaId}/despachos")
    public ResponseEntity<?> listarDespachos(
            @PathVariable UUID empresaId,
            @RequestParam(required = false) String fechaInicio,
            @RequestParam(required = false) String fechaFin,
            @RequestParam(required = false) String estado,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Acceso denegado a logística ajena."));
        }

        List<Venta> despachos = ventaService.listarDespachosFiltros(empresaId, fechaInicio, fechaFin, estado);
        return ResponseEntity.ok(despachos);
    }

    @PutMapping("/{ventaId}/estado-despacho")
    public ResponseEntity<?> actualizarEstadoDespacho(
            @PathVariable UUID ventaId,
            @RequestBody Map<String, String> payload,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            String nuevoEstado = payload.get("estadoDespacho");
            if (nuevoEstado == null || nuevoEstado.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "El nuevo estado logístico es requerido."));
            }
            
            Venta ventaActualizada = ventaService.actualizarEstadoDespacho(ventaId, nuevoEstado, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.ok(ventaActualizada);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @Data
    public static class VentaRequestDTO {
        @NotNull(message = "El ID de la empresa es obligatorio")
        private UUID empresaId;
        
        @NotNull(message = "El ID del usuario (cajero) es obligatorio")
        private UUID usuarioId;
        
        private UUID consultorId; 
        private String tipoEntrega;
        private String estadoSunat;
        
        @NotBlank(message = "El método de pago es obligatorio (ej. EFECTIVO, TARJETA)")
        private String metodoPago;
        
        @NotBlank(message = "El tipo de comprobante es obligatorio (ej. BOLETA, FACTURA)")
        private String tipoComprobante;
        
        @Size(max = 15, message = "El documento del cliente no puede exceder los 15 caracteres")
        private String documentoCliente;
        
        @Size(max = 100, message = "El nombre del cliente es demasiado largo")
        private String nombreCliente;
        
        private String telefonoCliente;
        private String distritoEntrega;

        private String ultimosDigitosTarjeta;
        private String numeroReferencia;

        @PositiveOrZero(message = "El monto recibido no puede ser negativo")
        private BigDecimal montoRecibido;

        @PositiveOrZero(message = "El vuelto no puede ser negativo")
        private BigDecimal vuelto;

        private String direccionEntrega;
        private String referenciaEntrega;
        private String fechaEntregaProgramada;
        
        @PositiveOrZero(message = "El costo de flete no puede ser negativo")
        private BigDecimal costoFlete;

        @NotEmpty(message = "La venta debe contener al menos un detalle (producto)")
        private List<DetalleVenta> detalles;
    }
}
