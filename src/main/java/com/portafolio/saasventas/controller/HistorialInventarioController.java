package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.entity.HistorialInventario;
import com.portafolio.saasventas.service.HistorialInventarioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/historial-inventario")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"}) // Conexión a React
public class HistorialInventarioController {

    private final HistorialInventarioService historialService;

    public HistorialInventarioController(HistorialInventarioService historialService) {
        this.historialService = historialService;
    }

    // =================================================================================
    //  BLINDAJE 1: Evitar que un inquilino altere el stock de la empresa vecina
    // =================================================================================
    @PostMapping
    public ResponseEntity<?> registrarMovimiento(
            @RequestBody HistorialInventario historial,
            @RequestAttribute("empresaId") String tokenEmpresaId) { // Extraído de la Pulsera VIP
        
        try {
            // Validación de seguridad para asegurar que el movimiento pertenece al inquilino actual
            if (historial.getEmpresa() == null || !historial.getEmpresa().getId().toString().equals(tokenEmpresaId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Alerta de Seguridad: No puedes registrar movimientos de inventario para otra empresa."));
            }

            HistorialInventario nuevoMovimiento = historialService.registrarMovimiento(historial);
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevoMovimiento);
            
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // =================================================================================
    //  BLINDAJE 2: Evitar que un inquilino espíe el Kardex (movimientos) de otro
    // =================================================================================
    @GetMapping("/empresa/{empresaId}/producto/{productoId}")
    public ResponseEntity<?> obtenerKardex(
            @PathVariable UUID empresaId, 
            @PathVariable UUID productoId,
            @RequestAttribute("empresaId") String tokenEmpresaId) { // Extraído de la Pulsera VIP
        
        // Verificamos que el ID de la URL coincida con el ID oculto en el Token
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver el Kardex de esta empresa."));
        }

        return ResponseEntity.ok(historialService.verKardexDeProducto(empresaId, productoId));
    }
}