package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.dto.NuevoEmpleadoDTO;
import com.portafolio.saasventas.entity.Usuario;
import com.portafolio.saasventas.service.UsuarioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/usuarios")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping
    public ResponseEntity<Usuario> registrarUsuario(@RequestBody Usuario usuario) {
        Usuario nuevoUsuario = usuarioService.registrarUsuario(usuario);
        return ResponseEntity.status(HttpStatus.CREATED).body(nuevoUsuario);
    }

    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<Iterable<Usuario>> listarTrabajadores(@PathVariable UUID empresaId) {
        return ResponseEntity.ok(usuarioService.listarTrabajadoresPorTienda(empresaId));
    }

    @PostMapping("/empresa/{empresaId}/empleados")
    public ResponseEntity<Usuario> registrarEmpleado(
            @PathVariable UUID empresaId, 
            @RequestBody NuevoEmpleadoDTO dto) {
        
        Usuario nuevoEmpleado = usuarioService.crearEmpleado(empresaId, dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(nuevoEmpleado);
    }

    // ==========================================
    // NUEVO: PERMITIR EDICIÓN DE EMPLEADOS (DNI, ROL, ETC)
    // ==========================================
    @PutMapping("/{id}")
    public ResponseEntity<Usuario> actualizarEmpleado(@PathVariable UUID id, @RequestBody NuevoEmpleadoDTO dto) {
        try {
            Usuario actualizado = usuarioService.actualizarEmpleado(id, dto);
            return ResponseEntity.ok(actualizado);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    // ==========================================
    // NUEVO: PERMITIR DAR DE BAJA (ELIMINAR)
    // ==========================================
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> darDeBajaEmpleado(@PathVariable UUID id) {
        usuarioService.darDeBaja(id);
        return ResponseEntity.ok().build();
    }
}
