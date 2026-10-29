package com.portafolio.saasventas.service;

import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.repository.EmpresaRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class EmpresaService {

    private final EmpresaRepository empresaRepository;

    public EmpresaService(EmpresaRepository empresaRepository) {
        this.empresaRepository = empresaRepository;
    }

    public Empresa registrarEmpresa(Empresa empresa) {
        // En un futuro, aquí podríamos agregar código para validar con la SUNAT si el RUC existe
        return empresaRepository.save(empresa);
    }

    public Optional<Empresa> buscarPorId(UUID id) {
        return empresaRepository.findById(id);
    }
}