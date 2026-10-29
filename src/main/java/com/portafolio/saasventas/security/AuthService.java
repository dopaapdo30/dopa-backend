package com.portafolio.saasventas.security;

import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.entity.Rol;
import com.portafolio.saasventas.entity.Usuario;
import com.portafolio.saasventas.repository.EmpresaRepository;
import com.portafolio.saasventas.repository.RolRepository;
import com.portafolio.saasventas.repository.UsuarioRepository;
import com.portafolio.saasventas.service.AuditoriaService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId; // 🔥 IMPORT AGREGADO PARA LA ZONA HORARIA
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final RolRepository rolRepository; 
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;

    private static final int MAX_INTENTOS = 3;
    private static final int MINUTOS_BLOQUEO = 15;

    public AuthService(UsuarioRepository usuarioRepository, EmpresaRepository empresaRepository,
                       RolRepository rolRepository, JwtService jwtService, 
                       AuthenticationManager authenticationManager, PasswordEncoder passwordEncoder,
                       AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.rolRepository = rolRepository;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        } catch (LockedException e) {
            throw new RuntimeException("Cuenta bloqueada por múltiples intentos fallidos. Inténtalo más tarde.");
        } catch (BadCredentialsException e) {
            registrarIntentoFallido(request.email());
            throw new RuntimeException("Credenciales incorrectas.");
        }

        var user = usuarioRepository.findByEmail(request.email()).orElseThrow();
        
        if (user.getIntentosFallidos() > 0) {
            user.setIntentosFallidos(0);
            user.setFechaDesbloqueo(null);
            usuarioRepository.save(user);
        }

        // 🔥 AUDITORÍA: LOGIN EXITOSO
        auditoriaService.registrarAccion(user.getEmpresa().getId(), user.getEmail(), "LOGIN_EXITOSO", "Sesión iniciada correctamente.");
        
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("empresaId", user.getEmpresa().getId().toString());
        extraClaims.put("rol", user.getRol().getNombre());
        extraClaims.put("usuarioId", user.getId().toString());
        
        var jwtToken = jwtService.generarToken(extraClaims, user);
        
        return new AuthResponse(jwtToken, user.getEmpresa().getId(), user.getId(), user.getRol().getNombre());
    }

    private void registrarIntentoFallido(String email) {
        Optional<Usuario> usuarioOpt = usuarioRepository.findByEmail(email);
        if (usuarioOpt.isPresent()) {
            Usuario usuario = usuarioOpt.get();
            if (usuario.getFechaDesbloqueo() != null && LocalDateTime.now().isBefore(usuario.getFechaDesbloqueo())) {
                throw new RuntimeException("Cuenta bloqueada.");
            }
            int intentos = (usuario.getIntentosFallidos() == null ? 0 : usuario.getIntentosFallidos()) + 1;
            usuario.setIntentosFallidos(intentos);

            if (intentos >= MAX_INTENTOS) {
                usuario.setFechaDesbloqueo(LocalDateTime.now().plusMinutes(MINUTOS_BLOQUEO));
                usuarioRepository.save(usuario);
                // 🔥 AUDITORÍA: BLOQUEO
                auditoriaService.registrarAccion(usuario.getEmpresa().getId(), usuario.getEmail(), "BLOQUEO_SEGURIDAD", "Cuenta bloqueada por 15 min.");
                throw new RuntimeException("Cuenta bloqueada por " + MINUTOS_BLOQUEO + " minutos.");
            } else {
                // 🔥 AUDITORÍA: INTENTO FALLIDO
                auditoriaService.registrarAccion(usuario.getEmpresa().getId(), usuario.getEmail(), "LOGIN_FALLIDO", "Intento fallido " + intentos + "/" + MAX_INTENTOS);
            }
            usuarioRepository.save(usuario);
        }
    }

    @Transactional
    // 🔥 FIRMA MODIFICADA: Ahora recibe la ipRegistro
    public AuthResponse register(String nombreEmpresa, String email, String rawPassword, String ipRegistro) {
        if (usuarioRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("El correo ya está registrado en el sistema");
        }
        Empresa nuevaEmpresa = new Empresa();
        nuevaEmpresa.setRazonSocial(nombreEmpresa); 
        nuevaEmpresa.setRuc(String.valueOf(System.currentTimeMillis()).substring(2, 13)); 

        // =================================================================================
        // 🔥 SELLADO LEGAL OBLIGATORIO AL CREAR LA EMPRESA (LEY 29733)
        // =================================================================================
        nuevaEmpresa.setVersionDocumentoLegal("v1.0-Borrador-Oct2026");
        nuevaEmpresa.setFechaAceptacionLegales(LocalDateTime.now(ZoneId.of("America/Lima")));
        nuevaEmpresa.setIpAceptacion(ipRegistro != null && !ipRegistro.isEmpty() ? ipRegistro : "IP_DESCONOCIDA");
        
        empresaRepository.save(nuevaEmpresa);

        Rol rolAdmin = rolRepository.findById(2).orElseThrow();

        Usuario nuevoUsuario = new Usuario();
        nuevoUsuario.setEmail(email);
        nuevoUsuario.setPasswordHash(passwordEncoder.encode(rawPassword)); 
        nuevoUsuario.setNombreCompleto("Administrador Principal"); 
        nuevoUsuario.setEmpresa(nuevaEmpresa);
        nuevoUsuario.setRol(rolAdmin); 
        usuarioRepository.save(nuevoUsuario);

        auditoriaService.registrarAccion(nuevaEmpresa.getId(), email, "EMPRESA_CREADA", "Se registró la empresa: " + nombreEmpresa + " con IP: " + (ipRegistro != null ? ipRegistro : "Desconocida"));

        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("empresaId", nuevaEmpresa.getId().toString());
        extraClaims.put("rol", rolAdmin.getNombre());
        extraClaims.put("usuarioId", nuevoUsuario.getId().toString());

        return new AuthResponse(jwtService.generarToken(extraClaims, nuevoUsuario), nuevaEmpresa.getId(), nuevoUsuario.getId(), nuevoUsuario.getRol().getNombre());
    }
}
