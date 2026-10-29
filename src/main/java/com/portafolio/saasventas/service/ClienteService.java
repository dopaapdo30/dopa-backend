package com.portafolio.saasventas.service;

import com.portafolio.saasventas.entity.Cliente;
import com.portafolio.saasventas.repository.ClienteRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final AuditoriaService auditoriaService; // 🔥 SE INYECTA AUDITORÍA

    public ClienteService(ClienteRepository clienteRepository, AuditoriaService auditoriaService) {
        this.clienteRepository = clienteRepository;
        this.auditoriaService = auditoriaService;
    }

    // =========================================================================
    // REGISTRAR: Validando que el documento no esté duplicado en la misma empresa
    // =========================================================================
    public Cliente registrarCliente(Cliente cliente) {
        boolean existe = clienteRepository.existsByDocumentoAndEmpresaId(
            cliente.getDocumento(), 
            cliente.getEmpresa().getId()
        );

        if (existe) {
            throw new RuntimeException("Ya existe un cliente registrado con el documento: " + cliente.getDocumento());
        }

        return clienteRepository.save(cliente);
    }

    public List<Cliente> listarClientesPorEmpresa(UUID empresaId) {
        return clienteRepository.findByEmpresaId(empresaId);
    }

    // =========================================================================
    //  BLINDAJE INTERNO: Actualizar Cliente (Candado de Doble Verificación)
    // =========================================================================
    public Cliente actualizarCliente(UUID id, Cliente clienteActualizado, UUID empresaId) {
        Cliente clienteExistente = clienteRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: El cliente no existe o pertenece a otra empresa."));

        clienteExistente.setNombre(clienteActualizado.getNombre());
        clienteExistente.setDocumento(clienteActualizado.getDocumento());
        clienteExistente.setTipoDocumento(clienteActualizado.getTipoDocumento());
        clienteExistente.setEmail(clienteActualizado.getEmail());
        clienteExistente.setTelefono(clienteActualizado.getTelefono());
        clienteExistente.setDireccion(clienteActualizado.getDireccion());

        return clienteRepository.save(clienteExistente);
    }

    // =========================================================================
    //  DERECHOS ARCO: ANONIMIZACIÓN (Reemplaza a la eliminación física)
    // =========================================================================
    @Transactional
    public void anonimizarCliente(UUID id, UUID empresaId, String motivo) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String actor = auth.getName();
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ADMINISTRADOR"));
        
        if (!isAdmin) {
            throw new RuntimeException("Alerta de Seguridad: Solo el ADMINISTRADOR puede anonimizar datos.");
        }
        if (motivo == null || motivo.trim().isEmpty()) {
            throw new RuntimeException("Es obligatorio proporcionar un motivo legal para la anonimización.");
        }

        Cliente cliente = clienteRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Cliente no encontrado o pertenece a otra empresa."));

        String docOriginal = cliente.getDocumento();
        
        // 🔥 FRAGMENTO ÚNICO PARA EVITAR CHOCAR CON LA RESTRICCIÓN DE BD "UNIQUE"
        String sufijoUnico = UUID.randomUUID().toString().substring(0, 8); 

        // Máscara de datos (Neutros y Únicos) para preservar el historial de ventas
        cliente.setNombre("ANONIMIZADO-" + sufijoUnico);
        cliente.setDocumento(sufijoUnico); 
        cliente.setEmail(sufijoUnico + "@borrado.legal");
        cliente.setTelefono("000000000");
        cliente.setDireccion("Dato eliminado por Ley 29733 a solicitud del titular");

        clienteRepository.save(cliente);

        // 🔥 AUDITORÍA: REGISTRO FORENSE DE ANONIMIZACIÓN (LEY 29733)
        auditoriaService.registrarAccion(empresaId, actor, "DERECHOS_ARCO_ANONIMIZACION", 
            "Motivo: " + motivo + " | Doc Original enmascarado: " + docOriginal);
    }

    // =========================================================================
    //  DERECHOS ARCO: EXPORTACIÓN DE DATOS PERSONALES
    // =========================================================================
    public Cliente exportarDatosCliente(UUID id, UUID empresaId) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String actor = auth.getName();
        boolean isAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ADMINISTRADOR"));
        
        if (!isAdmin) {
            throw new RuntimeException("Alerta de Seguridad: Solo el ADMINISTRADOR puede exportar datos.");
        }

        Cliente cliente = clienteRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Cliente no encontrado o pertenece a otra empresa."));

        // 🔥 AUDITORÍA: REGISTRO FORENSE DE EXPORTACIÓN
        auditoriaService.registrarAccion(empresaId, actor, "DERECHOS_ARCO_EXPORTACION", 
            "El administrador exportó los datos personales del cliente: " + cliente.getDocumento());

        return cliente;
    }
}
