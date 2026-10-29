package com.portafolio.saasventas.dto;

import lombok.Data;
import java.util.UUID;

@Data
public class MovimientoInventarioDTO {
    private UUID usuarioId;
    private String tipoMovimiento; // "ENTRADA" o "SALIDA"
    private Integer cantidad;
    private String motivo;
}
