package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.Venta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

@Repository
public interface VentaRepository extends JpaRepository<Venta, UUID> {
    
    // =========================================================================
    //  EL CANDADO: Buscar una venta por su ID, exigiendo el ID de la empresa
    // =========================================================================
    Optional<Venta> findByIdAndEmpresaId(UUID id, UUID empresaId);

    // Buscar todas las ventas realizadas por una empresa específica
    List<Venta> findByEmpresaId(UUID empresaId);
    
    // Sumar el total de ventas de una empresa en un rango de fechas (Excluye ANULADOS y PREVENTAS)
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.empresa.id = :empresaId AND v.estadoSunat NOT IN ('ANULADO', 'PREVENTA') AND v.fechaVenta BETWEEN :inicio AND :fin")
    BigDecimal sumarIngresosPorEmpresaYFecha(@Param("empresaId") UUID empresaId, @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    // Contar la cantidad de ventas de una empresa en un rango de fechas (Excluye ANULADOS y PREVENTAS)
    @Query("SELECT COUNT(v) FROM Venta v WHERE v.empresa.id = :empresaId AND v.estadoSunat NOT IN ('ANULADO', 'PREVENTA') AND v.fechaVenta BETWEEN :inicio AND :fin")
    Long contarVentasPorEmpresaYFecha(@Param("empresaId") UUID empresaId, @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    Optional<Venta> findByCodigoPreventaAndEmpresaId(String codigoPreventa, UUID empresaId);

    long countByEmpresaIdAndTipoComprobante(UUID empresaId, String tipoComprobante);

    Optional<Venta> findFirstByEmpresaIdAndTipoComprobanteOrderBySerieCorrelativoDesc(UUID empresaId, String tipoComprobante);

    List<Venta> findByEstadoSunat(String estadoSunat);

    // =========================================================================
    // 🔥 CONSULTAS BLINDADAS PARA CONCURRENCIA Y REINTENTOS (TAREAS T1 y T2)
    // =========================================================================

    // 1. Reclamo individual (Async). Incrementa intento +1 y revisa proximo_intento_envio
    @Modifying
    @Query(value = "UPDATE ventas SET estado_sunat = 'ENVIANDO', fecha_envio_inicio = CURRENT_TIMESTAMP, intentos_envio = COALESCE(intentos_envio, 0) + 1 WHERE id = :id AND estado_sunat = 'PENDIENTE' AND (proximo_intento_envio IS NULL OR proximo_intento_envio <= CURRENT_TIMESTAMP)", nativeQuery = true)
    int reclamarVentaAtomo(@Param("id") UUID id);

    // 2. Bloqueo para Cron (Calculado en Java para compatibilidad H2/PostgreSQL)
    @Query(value = "SELECT id FROM ventas WHERE " +
           "(estado_sunat = 'PENDIENTE' AND (proximo_intento_envio IS NULL OR proximo_intento_envio <= :ahora)) " +
           "OR (estado_sunat = 'ENVIANDO' AND fecha_envio_inicio < :limiteTiempo) " +
           "ORDER BY proximo_intento_envio ASC NULLS FIRST, fecha_venta ASC LIMIT :limite " +
           "FOR UPDATE SKIP LOCKED", nativeQuery = true)
    List<UUID> buscarIdsParaCronConBloqueo(
           @Param("ahora") LocalDateTime ahora, 
           @Param("limiteTiempo") LocalDateTime limiteTiempo, 
           @Param("limite") int limite);

    // 3. Reclamo por lotes (Cron). Incrementa intento +1
    @Modifying
    @Query(value = "UPDATE ventas SET estado_sunat = 'ENVIANDO', fecha_envio_inicio = CURRENT_TIMESTAMP, intentos_envio = COALESCE(intentos_envio, 0) + 1 WHERE id IN :ids", nativeQuery = true)
    int marcarLoteEnviando(@Param("ids") List<UUID> ids);
}
