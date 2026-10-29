package com.portafolio.saasventas.dto;

import java.math.BigDecimal;

public class VentaDiariaDTO {

    private String dia;
    private BigDecimal total;

    // Constructor vacío (Este es el que soluciona tu error de la línea 108)
    public VentaDiariaDTO() {
    }

    // Constructor con parámetros (Excelente práctica a nivel corporativo)
    public VentaDiariaDTO(String dia, BigDecimal total) {
        this.dia = dia;
        this.total = total;
    }

    // --- Getters y Setters ---

    public String getDia() {
        return dia;
    }

    public void setDia(String dia) {
        this.dia = dia;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }
}
