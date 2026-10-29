package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.DetalleVenta;
import com.portafolio.saasventas.dto.CategoriaVentasDTO;
import com.portafolio.saasventas.dto.TopProductoDTO;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, UUID> {

    // Consulta HQL: Extrae el SKU y agrupa correctamente (Excluye ANULADOS y PREVENTAS)
    @Query("SELECT p.nombre AS nombre, p.codigoBarras AS codigoBarras, SUM(d.cantidad) AS cantidadTotal, SUM(d.subtotal) AS totalGenerado " +
           "FROM DetalleVenta d JOIN d.producto p JOIN d.venta v " +
           "WHERE v.empresa.id = :empresaId AND v.estadoSunat NOT IN ('ANULADO', 'PREVENTA') " +
           "GROUP BY p.id, p.nombre, p.codigoBarras " +
           "ORDER BY SUM(d.cantidad) DESC")
    List<TopProductoDTO> buscarTopProductosPorEmpresa(@Param("empresaId") UUID empresaId, Pageable pageable);

    // 1. Calcula la Ganancia Pura (Utilidad Neta) descontando el precio de compra (Excluye ANULADOS y PREVENTAS)
    @Query("SELECT COALESCE(SUM(d.cantidad * (d.precioUnitario - p.precioCompra)), 0) " +
           "FROM DetalleVenta d JOIN d.producto p JOIN d.venta v " +
           "WHERE v.empresa.id = :empresaId AND v.estadoSunat NOT IN ('ANULADO', 'PREVENTA') AND v.fechaVenta BETWEEN :inicio AND :fin")
    BigDecimal calcularUtilidadNetaHoy(@Param("empresaId") UUID empresaId, @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    // 2. Calcula las ventas de hoy agrupadas POR CATEGORÍA (Excluye ANULADOS y PREVENTAS)
    @Query("SELECT c.nombre AS categoria, COALESCE(SUM(d.subtotal), 0) AS ventasHoy " +
           "FROM DetalleVenta d JOIN d.producto p JOIN p.categoria c JOIN d.venta v " +
           "WHERE v.empresa.id = :empresaId AND v.estadoSunat NOT IN ('ANULADO', 'PREVENTA') AND v.fechaVenta BETWEEN :inicio AND :fin GROUP BY c.id, c.nombre")
    List<CategoriaVentasDTO> obtenerVentasHoyPorCategoria(@Param("empresaId") UUID empresaId, @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);
}
