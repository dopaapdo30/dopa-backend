package com.portafolio.saasventas.service;

import com.portafolio.saasventas.entity.Auditoria;
import com.portafolio.saasventas.repository.AuditoriaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class AuditoriaService {

    private final AuditoriaRepository auditoriaRepository;

    public AuditoriaService(AuditoriaRepository auditoriaRepository) {
        this.auditoriaRepository = auditoriaRepository;
    }

    public void registrarAccion(UUID empresaId, String usuario, String accion, String detalle) {
        Auditoria auditoria = new Auditoria();
        auditoria.setEmpresaId(empresaId);
        auditoria.setUsuario(usuario);
        auditoria.setAccion(accion);
        auditoria.setDetalle(detalle);
        auditoriaRepository.save(auditoria);
    }

    public Page<Auditoria> listarHistorialPorEmpresa(UUID empresaId, Pageable pageable) {
        return auditoriaRepository.findByEmpresaIdOrderByFechaHoraDesc(empresaId, pageable);
    }
}
