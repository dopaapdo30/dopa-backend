package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.service.EmpresaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/empresas")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"}) // Conexión a React
public class EmpresaController {

    private final EmpresaService empresaService;

    public EmpresaController(EmpresaService empresaService) {
        this.empresaService = empresaService;
    }

    // =================================================================================
    // 🔥 BLINDAJE 1: Bloqueo de ruta obsoleta y peligrosa
    // Las empresas nuevas ahora se crean de forma segura a través de AuthController.
    // Evitamos que usuarios logueados creen "empresas basura" directamente aquí.
    // =================================================================================
    @PostMapping
    public ResponseEntity<?> registrarEmpresa(@RequestBody Empresa empresa) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", "Ruta bloqueada por seguridad. Para registrar una nueva empresa, utilice /api/auth/register"));
    }

    // =================================================================================
    // 🔥 BLINDAJE 2: Evitar que un inquilino espíe los datos privados de otra empresa
    // =================================================================================
    @GetMapping("/{id}")
    public ResponseEntity<?> buscarEmpresa(
            @PathVariable UUID id,
            @RequestAttribute("empresaId") String tokenEmpresaId) { // Extraído de la "Pulsera VIP"
        
        // Verificamos que el ID de la URL coincida con el ID oculto en el Token
        if (!id.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver los datos privados de esta empresa."));
        }

        return empresaService.buscarPorId(id)
                .map(empresa -> ResponseEntity.ok((Object) empresa))
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of("error", "Empresa no encontrada en la base de datos.")));
    }
}