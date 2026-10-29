package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.HistorialInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface HistorialInventarioRepository extends JpaRepository<HistorialInventario, UUID> {
    
    // =========================================================================
    //  EL CANDADO: Buscar un movimiento del Kardex exigiendo el ID de la empresa
    // (Por si en el futuro intentan auditar, editar o borrar un movimiento)
    // =========================================================================
    Optional<HistorialInventario> findByIdAndEmpresaId(UUID id, UUID empresaId);

    // 1. El método que yo necesito para el nuevo flujo:
    List<HistorialInventario> findByProductoIdOrderByFechaRegistroDesc(UUID productoId);
    
    // 2. El método que tu servicio antiguo necesita para no marcar error rojo:
    List<HistorialInventario> findByEmpresaIdAndProductoId(UUID empresaId, UUID productoId);
}