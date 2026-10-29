package com.portafolio.saasventas.dto;
import java.math.BigDecimal;

public interface CategoriaStatsDTO {
    String getCategoria();
    Long getTotalProductos();
    BigDecimal getCapitalInvertido();
}
