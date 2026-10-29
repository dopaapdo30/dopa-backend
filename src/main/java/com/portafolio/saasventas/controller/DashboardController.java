package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.dto.DashboardDTO;
import com.portafolio.saasventas.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"}) // Conexión segura a React
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    // =================================================================================
    //  BLINDAJE FINAL: Evitar que un inquilino espíe las métricas y ganancias de otro
    // =================================================================================
    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<?> obtenerEstadisticas(
            @PathVariable UUID empresaId,
            @RequestParam(defaultValue = "semana") String filtro,
            @RequestAttribute("empresaId") String tokenEmpresaId) { // Extraído de la Pulsera VIP
        
        // Verificamos que el ID de la URL coincida con el ID oculto en el Token
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver las estadísticas de esta empresa."));
        }

        DashboardDTO stats = dashboardService.obtenerEstadisticas(empresaId, filtro);
        return ResponseEntity.ok(stats);
    }
}
