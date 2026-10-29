package com.portafolio.saasventas.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL) // Magia pura: Si 'detalles' es null, no lo envía al Frontend
public class ErrorResponseDTO {
    private int status;
    private String error;
    private String message;
    private LocalDateTime timestamp;
    private Map<String, String> detalles; // <-- NUEVO: Para decirle a React exactamente qué campos fallaron

    public ErrorResponseDTO(int status, String error, String message, LocalDateTime timestamp) {
        this.status = status;
        this.error = error;
        this.message = message;
        this.timestamp = timestamp;
    }

    public ErrorResponseDTO(int status, String error, String message, LocalDateTime timestamp, Map<String, String> detalles) {
        this.status = status;
        this.error = error;
        this.message = message;
        this.timestamp = timestamp;
        this.detalles = detalles;
    }
}


