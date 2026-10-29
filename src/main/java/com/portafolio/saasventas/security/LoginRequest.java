package com.portafolio.saasventas.security;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        
        @NotBlank(message = "El correo electrónico es obligatorio")
        @Email(message = "El formato del correo electrónico no es válido")
        String email,
        
        @NotBlank(message = "La contraseña es obligatoria")
        String password
) {
}
