package com.portafolio.saasventas.service;

import com.portafolio.saasventas.dto.NuevoEmpleadoDTO;
import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.entity.Rol;
import com.portafolio.saasventas.entity.Usuario;
import com.portafolio.saasventas.repository.EmpresaRepository;
import com.portafolio.saasventas.repository.RolRepository;
import com.portafolio.saasventas.repository.UsuarioRepository;
import org.springframework.security.core.context.SecurityContextHolder; // 🔥 IMPORT DE SEGURIDAD
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService; // 🔥 INYECCIÓN DE AUDITORÍA

    public UsuarioService(
            UsuarioRepository usuarioRepository, 
            EmpresaRepository empresaRepository, 
            RolRepository rolRepository, 
            PasswordEncoder passwordEncoder,
            AuditoriaService auditoriaService) { // 🔥 AGREGADO AL CONSTRUCTOR
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.rolRepository = rolRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
    }

    public Usuario registrarUsuario(Usuario usuario) {
        usuario.setPasswordHash(passwordEncoder.encode(usuario.getPasswordHash()));
        return usuarioRepository.save(usuario);
    }

    public Iterable<Usuario> listarTrabajadoresPorTienda(UUID empresaId) {
        return usuarioRepository.findByEmpresaIdAndActivoTrue(empresaId);
    }

    @Transactional
    public Usuario crearEmpleado(UUID empresaId, NuevoEmpleadoDTO dto) {
        // Obtenemos el correo del Administrador que está creando al empleado
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new RuntimeException("Empresa no encontrada"));

        Rol rol = rolRepository.findByNombre(dto.getRol())
                .orElseThrow(() -> new RuntimeException("Rol no encontrado: " + dto.getRol()));

        if(usuarioRepository.findByEmail(dto.getEmail()).isPresent()) {
            throw new RuntimeException("Este correo ya está registrado en el sistema.");
        }

        Usuario nuevoUsuario = new Usuario();
        nuevoUsuario.setEmpresa(empresa);
        nuevoUsuario.setNombreCompleto(dto.getNombre());
        nuevoUsuario.setEmail(dto.getEmail());
        nuevoUsuario.setDni(dto.getDni());
        nuevoUsuario.setPasswordHash(passwordEncoder.encode(dto.getPassword())); 
        nuevoUsuario.setRol(rol);
        nuevoUsuario.setActivo(true);

        Usuario guardado = usuarioRepository.save(nuevoUsuario);

        // 🔥 AUDITORÍA: CREACIÓN DE EMPLEADO
        auditoriaService.registrarAccion(
            empresaId, 
            actor, 
            "USUARIO_CREADO", 
            "Se creó el usuario: " + dto.getEmail() + " con el rol: " + dto.getRol()
        );

        return guardado;
    }

    // ==========================================
    // NUEVO: ACTUALIZAR DATOS (INCLUIDO EL DNI)
    // ==========================================
    @Transactional
    public Usuario actualizarEmpleado(UUID id, NuevoEmpleadoDTO dto) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Empleado no encontrado"));

        Rol rol = rolRepository.findByNombre(dto.getRol())
                .orElseThrow(() -> new RuntimeException("Rol no encontrado"));

        String rolAnterior = usuario.getRol().getNombre();
        String rolNuevo = rol.getNombre();
        boolean rolCambiado = !rolAnterior.equals(rolNuevo);

        usuario.setNombreCompleto(dto.getNombre());
        usuario.setEmail(dto.getEmail());
        usuario.setDni(dto.getDni()); // Guarda el DNI editado
        usuario.setRol(rol);

        boolean passwordCambiada = false;
        if (dto.getPassword() != null && !dto.getPassword().trim().isEmpty()) {
            usuario.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
            passwordCambiada = true;
        }

        Usuario guardado = usuarioRepository.save(usuario);

        // 🔥 AUDITORÍA: CAMBIO DE ROL O CONTRASEÑA
        if (rolCambiado) {
            auditoriaService.registrarAccion(
                usuario.getEmpresa().getId(), 
                actor, 
                "CAMBIO_ROL", 
                "Usuario " + usuario.getEmail() + " | Rol anterior: " + rolAnterior + " -> Nuevo rol: " + rolNuevo
            );
        } else if (passwordCambiada) {
             auditoriaService.registrarAccion(
                usuario.getEmpresa().getId(), 
                actor, 
                "PASSWORD_RESETEADA", 
                "Se restableció la contraseña del usuario: " + usuario.getEmail()
            );
        }

        return guardado;
    }

    // ==========================================
    // NUEVO: DESACTIVAR EMPLEADO
    // ==========================================
    @Transactional
    public void darDeBaja(UUID id) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Empleado no encontrado"));
        usuario.setActivo(false);
        usuarioRepository.save(usuario);

        // 🔥 AUDITORÍA: DESACTIVACIÓN DE USUARIO
        auditoriaService.registrarAccion(
            usuario.getEmpresa().getId(), 
            actor, 
            "USUARIO_DESACTIVADO", 
            "Se dio de baja (desactivó) al usuario: " + usuario.getEmail()
        );
    }
}
