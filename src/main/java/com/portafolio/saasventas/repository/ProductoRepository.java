package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.dto.CategoriaStatsDTO;
import com.portafolio.saasventas.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, UUID> {
    
    // =========================================================================
    // 🔥 EL CANDADO: Buscar producto por ID y Empresa (Blindaje de Tenant)
    // =========================================================================
    Optional<Producto> findByIdAndEmpresaId(UUID id, UUID empresaId);

    // 1. Búsquedas básicas
    List<Producto> findByEmpresaId(UUID empresaId);
    List<Producto> findByEmpresaIdAndCategoriaId(UUID empresaId, UUID categoriaId);

    // 2. Generador de SKU
    @Query(value = "SELECT MAX(CAST(codigo_barras AS integer)) FROM productos WHERE empresa_id = :empresaId AND codigo_barras ~ '^[0-9]+$'", nativeQuery = true)
    Integer findMaxCodigoBarrasByEmpresaId(@Param("empresaId") UUID empresaId);

    // 3. MÉTODO ANTIGUO: Requerido por tu DashboardService.java
    Long countByEmpresaIdAndStockActualLessThan(UUID empresaId, Integer stockMinimo);

    // 4. MÉTODOS NUEVOS: Requeridos por ProductoService.java para las métricas del nuevo Dashboard
    @Query("SELECT COUNT(p) FROM Producto p WHERE p.empresa.id = :empresaId AND p.stockActual <= p.stockMinimo")
    Long contarProductosConBajoStock(@Param("empresaId") UUID empresaId);

    @Query("SELECT COALESCE(SUM(p.stockActual * p.precioCompra), 0) FROM Producto p WHERE p.empresa.id = :empresaId")
    Double calcularCapitalInvertido(@Param("empresaId") UUID empresaId);

    // Agrégalo debajo de tus otros métodos en ProductoRepository:
    @Query("SELECT COUNT(p) FROM Producto p WHERE p.empresa.id = :empresaId AND p.stockActual <= p.stockMinimo")
    Long contarProductosConStockCritico(@Param("empresaId") UUID empresaId);

    // 1. Calcula todo el dinero invertido en mercadería de la tienda
    @Query("SELECT SUM(p.precioCompra * p.stockActual) FROM Producto p WHERE p.empresa.id = :empresaId")
    BigDecimal calcularCapitalInvertidoTotal(@Param("empresaId") UUID empresaId);

    // 2. Calcula cuántos productos y cuánto capital hay POR CATEGORÍA
    @Query("SELECT c.nombre AS categoria, COUNT(p.id) AS totalProductos, SUM(p.precioCompra * p.stockActual) AS capitalInvertido " +
           "FROM Producto p JOIN p.categoria c WHERE p.empresa.id = :empresaId GROUP BY c.id, c.nombre")
    List<CategoriaStatsDTO> obtenerEstadisticasPorCategoria(@Param("empresaId") UUID empresaId);

    // NUEVO: Generador de SKU que ignora los códigos de barra de fábrica
    @Query(value = "SELECT MAX(CAST(sku AS integer)) FROM productos WHERE empresa_id = :empresaId AND sku ~ '^[0-9]+$'", nativeQuery = true)
    Integer findMaxSkuByEmpresaId(@Param("empresaId") UUID empresaId);

    Long countByEmpresaId(UUID empresaId);
}