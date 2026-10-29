package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.service.AuditoriaService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auditoria")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    public AuditoriaController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    // Endpoint Paginado. Ejemplo: /api/auditoria/empresa/123?page=0&size=10
    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<?> listarAuditoria(
            @PathVariable UUID empresaId,
            @RequestAttribute("empresaId") String tokenEmpresaId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: Acceso denegado a auditoría ajena."));
        }

        return ResponseEntity.ok(auditoriaService.listarHistorialPorEmpresa(empresaId, PageRequest.of(page, size)));
    }
}
