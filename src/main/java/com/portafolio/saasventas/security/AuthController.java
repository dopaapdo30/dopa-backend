package com.portafolio.saasventas.security;

import jakarta.servlet.http.HttpServletRequest; // 🔥 IMPORT AGREGADO PARA LEER LA IP
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:5173")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // =================================================================================
    // 🔥 ENLACE DE VALIDACIÓN: @Valid verifica el email y password del LoginRequest
    // =================================================================================
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    // =================================================================================
    // 🔥 ENLACE DE VALIDACIÓN: @Valid verifica las reglas del RegisterRequest
    // =================================================================================
    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest) { // 🔥 SE INYECTA LA PETICIÓN WEB
        try {
            // Extraemos los datos del record (en los records se usan los métodos directos sin "get")
            String nombreEmpresa = request.nombre();
            String email = request.email();
            String password = request.password();

            // 🔥 CAPTURAMOS LA IP DEL CLIENTE PARA LA AUDITORÍA LEGAL LEY 29733
            String ipCliente = servletRequest.getRemoteAddr();

            // Mandamos los datos al Servicio incluyendo la IP capturada
            AuthResponse response = authService.register(nombreEmpresa, email, password, ipCliente);

            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
