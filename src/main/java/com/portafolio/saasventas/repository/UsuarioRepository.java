package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    
    // Método que agregamos para la seguridad (Login con JWT)
    Optional<Usuario> findByEmail(String email);
    
    // Método que restauramos para tu lógica Multi-tenant original
    List<Usuario> findByEmpresaIdAndActivoTrue(UUID empresaId);
}