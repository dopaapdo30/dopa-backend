package com.portafolio.saasventas.dto;

import java.math.BigDecimal;

// Esta interfaz es una "Proyección" avanzada de Spring Data. 
public interface TopProductoDTO {
    String getNombre();
    String getCodigoBarras(); // ¡EL PUENTE HACIA REACT SOLUCIONADO!
    Long getCantidadTotal();
    BigDecimal getTotalGenerado(); // Suma del dinero que generó este producto
}
