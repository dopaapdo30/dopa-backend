package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClienteRepository extends JpaRepository<Cliente, UUID> {
    
    // =========================================================================
    //  EL CANDADO: Buscar un cliente por su ID, exigiendo el ID de la empresa
    // =========================================================================
    Optional<Cliente> findByIdAndEmpresaId(UUID id, UUID empresaId);

    // Método Multi-Tenant: Buscar todos los clientes que pertenecen a una empresa específica
    List<Cliente> findByEmpresaId(UUID empresaId);

    // Buscar un cliente por su DNI o RUC dentro de la empresa
    boolean existsByDocumentoAndEmpresaId(String documento, UUID empresaId);
}