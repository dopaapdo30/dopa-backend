package com.portafolio.saasventas.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

@Entity
@Table(name = "auditorias")
@Data
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Permitimos null por si un hacker intenta login con un correo que no pertenece a ninguna empresa
    @Column(name = "empresa_id")
    private UUID empresaId;

    @Column(nullable = false, length = 150)
    private String usuario; // Quién lo hizo (Ej: cajero@empresa.com)

    @Column(nullable = false, length = 100)
    private String accion; // Ej: "VENTA_ANULADA", "LOGIN_FALLIDO", "STOCK_MODIFICADO"

    @Column(columnDefinition = "TEXT", nullable = false)
    private String detalle; // Ej: "Anuló la venta ID 1234 por motivo X"

    @Column(name = "fecha_hora", nullable = false, updatable = false)
    private LocalDateTime fechaHora;

    @PrePersist
    public void prePersist() {
        // Garantiza que el servidor guarde la hora de Perú, incluso si está alojado en AWS EE.UU.
        this.fechaHora = ZonedDateTime.now(ZoneId.of("America/Lima")).toLocalDateTime();
    }
}
