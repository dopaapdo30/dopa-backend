package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CategoriaRepository extends JpaRepository<Categoria, UUID> {
    
    // Método para buscar las categorías de una empresa específica (Para el GET)
    List<Categoria> findByEmpresaId(UUID empresaId);

    // =========================================================================
    //  EL CANDADO: Buscar una categoría por su ID, pero EXIGIENDO que 
    // pertenezca al ID de la empresa solicitante.
    // =========================================================================
    Optional<Categoria> findByIdAndEmpresaId(UUID id, UUID empresaId);
}