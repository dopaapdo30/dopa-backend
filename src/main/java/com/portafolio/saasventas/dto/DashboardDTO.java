package com.portafolio.saasventas.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map; // <- Importante agregar esto

public class DashboardDTO {
    
    // --- Campos que ya tenías ---
    private BigDecimal ingresosHoy;
    private Long cantidadVentasHoy;
    private Long productosStockBajo;
    private Long totalProductos; 
    private List<TopProductoDTO> topProductos;
    private List<VentaDiariaDTO> ventasSemana;

    // --- Los 3 campos NUEVOS que necesita el servicio ---
    private BigDecimal utilidadHoy;
    private BigDecimal capitalInvertidoTotal;
    private List<Map<String, Object>> rendimientoAreas;

    // Constructor vacío
    public DashboardDTO() {
    }

    // --- Getters y Setters que ya tenías ---

    public BigDecimal getIngresosHoy() {
        return ingresosHoy;
    }

    public void setIngresosHoy(BigDecimal ingresosHoy) {
        this.ingresosHoy = ingresosHoy;
    }

    public Long getCantidadVentasHoy() {
        return cantidadVentasHoy;
    }

    public void setCantidadVentasHoy(Long cantidadVentasHoy) {
        this.cantidadVentasHoy = cantidadVentasHoy;
    }

    public Long getProductosStockBajo() {
        return productosStockBajo;
    }

    public void setProductosStockBajo(Long productosStockBajo) {
        this.productosStockBajo = productosStockBajo;
    }

    public Long getTotalProductos() {
        return totalProductos;
    }

    public void setTotalProductos(Long totalProductos) {
        this.totalProductos = totalProductos;
    }

    public List<TopProductoDTO> getTopProductos() {
        return topProductos;
    }

    public void setTopProductos(List<TopProductoDTO> topProductos) {
        this.topProductos = topProductos;
    }

    public List<VentaDiariaDTO> getVentasSemana() {
        return ventasSemana;
    }

    public void setVentasSemana(List<VentaDiariaDTO> ventasSemana) {
        this.ventasSemana = ventasSemana;
    }

    // --- NUEVOS Getters y Setters para que desaparezcan las líneas rojas ---

    public BigDecimal getUtilidadHoy() {
        return utilidadHoy;
    }

    public void setUtilidadHoy(BigDecimal utilidadHoy) {
        this.utilidadHoy = utilidadHoy;
    }

    public BigDecimal getCapitalInvertidoTotal() {
        return capitalInvertidoTotal;
    }

    public void setCapitalInvertidoTotal(BigDecimal capitalInvertidoTotal) {
        this.capitalInvertidoTotal = capitalInvertidoTotal;
    }

    public List<Map<String, Object>> getRendimientoAreas() {
        return rendimientoAreas;
    }

    public void setRendimientoAreas(List<Map<String, Object>> rendimientoAreas) {
        this.rendimientoAreas = rendimientoAreas;
    }
}
