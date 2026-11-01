package com.portafolio.saasventas.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class EmpresaDTO {
    private UUID id;
    private String ruc;
    private String razonSocial;
    private String nombreComercial;
    private String direccion;
    private String telefono;
    private Boolean activo;
    private Boolean nubefactModoProduccion;
    private LocalDateTime createdAt;
}