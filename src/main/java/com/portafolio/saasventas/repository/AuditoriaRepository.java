package com.portafolio.saasventas.repository;

import com.portafolio.saasventas.entity.Auditoria;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AuditoriaRepository extends JpaRepository<Auditoria, UUID> {
    Page<Auditoria> findByEmpresaIdOrderByFechaHoraDesc(UUID empresaId, Pageable pageable);
}
