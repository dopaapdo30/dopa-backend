package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.entity.Cliente;
import com.portafolio.saasventas.service.ClienteService;
import jakarta.validation.Valid; 
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/clientes") 
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"}) 
public class ClienteController {

    private final ClienteService clienteService;

    public ClienteController(ClienteService clienteService) {
        this.clienteService = clienteService;
    }

    // =================================================================================
    // 🔥 BLINDAJE 1: Evitar que un inquilino registre clientes en otra empresa
    // =================================================================================
    @PostMapping
    public ResponseEntity<?> registrarCliente(
            @Valid @RequestBody Cliente cliente, 
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        try {
            if (cliente.getEmpresa() == null || !cliente.getEmpresa().getId().toString().equals(tokenEmpresaId)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Alerta de Seguridad: ID de empresa inválido o intento de manipulación de tenant."));
            }

            Cliente nuevoCliente = clienteService.registrarCliente(cliente);
            return ResponseEntity.status(HttpStatus.CREATED).body(nuevoCliente);
            
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // =================================================================================
    // 🔥 BLINDAJE 2: Evitar que un inquilino espíe la cartera de clientes de otra empresa
    // =================================================================================
    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<?> listarClientesPorEmpresa(
            @PathVariable UUID empresaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver los clientes de esta empresa."));
        }

        List<Cliente> clientes = clienteService.listarClientesPorEmpresa(empresaId);
        return ResponseEntity.ok(clientes);
    }

    // =================================================================================
    // 🔥 DERECHO A LA CANCELACIÓN (ANONIMIZACIÓN LEY 29733)
    // =================================================================================
    @DeleteMapping("/{id}")
    public ResponseEntity<?> anonimizarCliente(
            @PathVariable UUID id,
            @RequestParam String motivo, // <-- Obligatorio por ley para la auditoría
            @RequestAttribute("empresaId") String tokenEmpresaId) {
        
        try {
            clienteService.anonimizarCliente(id, UUID.fromString(tokenEmpresaId), motivo);
            return ResponseEntity.ok(Map.of("mensaje", "Datos personales anonimizados irreversiblemente."));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    // =================================================================================
    // 🔥 DERECHO AL ACCESO (EXPORTACIÓN JSON LEY 29733)
    // =================================================================================
    @GetMapping("/{id}/exportar")
    public ResponseEntity<?> exportarCliente(
            @PathVariable UUID id,
            @RequestAttribute("empresaId") String tokenEmpresaId) {
        
        try {
            Cliente cliente = clienteService.exportarDatosCliente(id, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.ok(cliente);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }
}
