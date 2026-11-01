package com.portafolio.saasventas.service;

import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.repository.EmpresaRepository;
import com.portafolio.saasventas.security.TokenEncryptionUtil;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class EmpresaService {

    private final EmpresaRepository empresaRepository;
    private final TokenEncryptionUtil tokenEncryptionUtil;

    // Inyectamos la herramienta de cifrado
    public EmpresaService(EmpresaRepository empresaRepository, TokenEncryptionUtil tokenEncryptionUtil) {
        this.empresaRepository = empresaRepository;
        this.tokenEncryptionUtil = tokenEncryptionUtil;
    }

    public Empresa registrarEmpresa(Empresa empresa) {
        // 🔥 T4: Si la empresa trae un token en texto plano, lo ciframos ANTES de guardarlo en BD
        if (empresa.getNubefactToken() != null && !empresa.getNubefactToken().isEmpty()) {
            String tokenCifrado = tokenEncryptionUtil.encrypt(empresa.getNubefactToken());
            empresa.setNubefactToken(tokenCifrado);
        }
        
        // En un futuro, aquí podríamos agregar código para validar con la SUNAT si el RUC existe
        return empresaRepository.save(empresa);
    }

    public Optional<Empresa> buscarPorId(UUID id) {
        return empresaRepository.findById(id);
    }
}
