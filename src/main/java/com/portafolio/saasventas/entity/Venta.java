package com.portafolio.saasventas.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@Entity
@Table(name = "ventas")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @JsonIgnoreProperties({"password", "empresa", "hibernateLazyInitializer", "handler"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario; 

    @JsonIgnoreProperties({"password", "empresa", "hibernateLazyInitializer", "handler"})
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "consultor_id")
    private Usuario consultor; 

    @Column(name = "codigo_preventa", length = 20)
    private String codigoPreventa; 

    @Column(name = "tipo_entrega", length = 20)
    private String tipoEntrega; 

    @Column(name = "direccion_entrega", length = 255)
    private String direccionEntrega; 

    @Column(name = "referencia_entrega", length = 500)
    private String referenciaEntrega; 
    
    // =========================================================================
    // 🔥 NUEVOS CAMPOS WMS LOGÍSTICA
    // =========================================================================
    @Column(name = "distrito_entrega", length = 100)
    private String distritoEntrega;
    
    @Column(name = "telefono_cliente", length = 20)
    private String telefonoCliente;

    @Column(name = "estado_despacho", length = 20)
    private String estadoDespacho = "PENDIENTE"; // PENDIENTE, EN_RUTA, ENTREGADO, CANCELADO
    // =========================================================================

    @Column(name = "fecha_entrega_programada", length = 50)
    private String fechaEntregaProgramada; 

    @Column(name = "tipo_comprobante", nullable = false, length = 20)
    private String tipoComprobante;

    @Column(name = "serie_correlativo", nullable = false, length = 15)
    private String serieCorrelativo;

    @Column(name = "documento_cliente", length = 15)
    private String documentoCliente;

    @Column(name = "nombre_cliente")
    private String nombreCliente;

    @Column(name = "estado_sunat", nullable = false, length = 20)
    private String estadoSunat = "PENDIENTE"; 

    // =========================================================================
    // 🔥 CAMPOS INTEGRACIÓN SUNAT (NUBEFACT / API PERÚ)
    // =========================================================================
    @Column(name = "hash_sunat", length = 255)
    private String hashSunat;

    @Column(name = "pdf_url", columnDefinition = "TEXT")
    private String pdfUrl;

    @Column(name = "xml_url", columnDefinition = "TEXT")
    private String xmlUrl;

    @Column(name = "mensaje_sunat", columnDefinition = "TEXT")
    private String mensajeSunat;
    // =========================================================================

    @Column(name = "ultimos_digitos_tarjeta", length = 4)
    private String ultimosDigitosTarjeta; 

    @Column(name = "numero_referencia", length = 50)
    private String numeroReferencia;

    @Column(name = "costo_flete", precision = 10, scale = 2)
    private BigDecimal costoFlete = BigDecimal.ZERO;

    @Column(name = "op_gravadas", nullable = false, precision = 10, scale = 2)
    private BigDecimal opGravadas;

    @Column(name = "igv", nullable = false, precision = 10, scale = 2)
    private BigDecimal igv;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Column(name = "monto_recibido", precision = 10, scale = 2)
    private BigDecimal montoRecibido;

    @Column(precision = 10, scale = 2)
    private BigDecimal vuelto;

    @Column(name = "metodo_pago", nullable = false, length = 50)
    private String metodoPago;

    @Column(name = "fecha_venta", updatable = false)
    private LocalDateTime fechaVenta;

    @Column(name = "fecha_anulacion")
    private LocalDateTime fechaAnulacion;
    
    // 🔥 CAMPO TAREA T1: CONTROL DE CONCURRENCIA
    @Column(name = "fecha_envio_inicio")
    private LocalDateTime fechaEnvioInicio;
    
    // 🔥 NUEVOS CAMPOS TAREA T2: LÍMITE DE REINTENTOS
    @Column(name = "intentos_envio")
    private Integer intentosEnvio = 0;

    @Column(name = "proximo_intento_envio")
    private LocalDateTime proximoIntentoEnvio;
    
    @OneToMany(mappedBy = "venta", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleVenta> detalles = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.fechaVenta = LocalDateTime.now();
        if (this.estadoSunat == null) {
            this.estadoSunat = "PENDIENTE";
        }
        if (this.estadoDespacho == null) {
            this.estadoDespacho = "PENDIENTE";
        }
    }
    
    public void addDetalle(DetalleVenta detalle) {
        detalles.add(detalle);
        detalle.setVenta(this);
    }

    // =========================================================================
    // Métodos explícitos para evitar errores de compilación con Lombok
    // =========================================================================
    
    public LocalDateTime getFechaEnvioInicio() {
        return fechaEnvioInicio;
    }

    public void setFechaEnvioInicio(LocalDateTime fechaEnvioInicio) {
        this.fechaEnvioInicio = fechaEnvioInicio;
    }

    public Integer getIntentosEnvio() {
        return intentosEnvio;
    }

    public void setIntentosEnvio(Integer intentosEnvio) {
        this.intentosEnvio = intentosEnvio;
    }

    public LocalDateTime getProximoIntentoEnvio() {
        return proximoIntentoEnvio;
    }

    public void setProximoIntentoEnvio(LocalDateTime proximoIntentoEnvio) {
        this.proximoIntentoEnvio = proximoIntentoEnvio;
    }
}
