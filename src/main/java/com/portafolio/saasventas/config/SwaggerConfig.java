package com.portafolio.saasventas.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "API SaaS Ventas e Inventario", 
        version = "1.0",
        description = "Documentación oficial del Backend para el Sistema Inteligente de Gestión de Ventas"
    ),
    // Esta línea le dice a Swagger que TODAS las rutas por defecto pedirán Token
    security = @SecurityRequirement(name = "Bearer Authentication")
)
@SecurityScheme(
    // Aquí configuramos el formato visual del candadito en Swagger
    name = "Bearer Authentication",
    type = SecuritySchemeType.HTTP,
    bearerFormat = "JWT",
    scheme = "bearer"
)
public class SwaggerConfig {
    // Archivo de configuración para habilitar el candado de seguridad en la UI
}