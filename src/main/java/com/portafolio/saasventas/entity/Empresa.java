package com.portafolio.saasventas.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

@Data // Magia de Lombok: Genera automáticamente los Getters, Setters y toString
@Entity // Le dice a Spring Boot "¡Ey! Esta clase es una tabla de la base de datos"
@Table(name = "empresas") // Le indicamos el nombre exacto de la tabla en PostgreSQL
public class Empresa {

    @Id // Marca este campo como la Llave Primaria
    @GeneratedValue(strategy = GenerationType.UUID) // Genera el UUID automáticamente y de forma segura
    private UUID id;

    @Column(unique = true, nullable = false, length = 11)
    private String ruc;

    @Column(name = "razon_social", nullable = false, length = 150)
    private String razonSocial;

    @Column(name = "nombre_comercial", length = 150)
    private String nombreComercial;

    @Column(length = 200)
    private String direccion;

    @Column(length = 20)
    private String telefono;

    private Boolean activo = true;

    // =========================================================================================
    // 🔥 TAREA T3: CREDENCIALES MULTI-TENANT (SUNAT/NUBEFACT)
    // =========================================================================================

    // Token único de Nubefact otorgado a cada empresa
    @Column(name = "nubefact_token", length = 255)
    private String nubefactToken;

    // URL específica a la que se envían las facturas (normalmente varía por ruta)
    @Column(name = "nubefact_url", length = 255)
    private String nubefactUrl;

    // Controla si la empresa está en modo pruebas o ya factura de verdad (producción)
    @Column(name = "nubefact_modo_produccion")
    private Boolean nubefactModoProduccion = false;

    // =========================================================================================

    @Column(name = "version_documento_legal", length = 50)
    private String versionDocumentoLegal;

    @Column(name = "fecha_aceptacion_legales")
    private LocalDateTime fechaAceptacionLegales;

    @Column(name = "ip_aceptacion", length = 45)
    private String ipAceptacion;

    // updatable = false asegura que la fecha de creación nunca cambie accidentalmente
    @Column(name = "created_at", updatable = false) 
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
