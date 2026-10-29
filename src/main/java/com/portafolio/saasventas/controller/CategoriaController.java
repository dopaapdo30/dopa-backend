package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.entity.Categoria;
import com.portafolio.saasventas.service.CategoriaService;
import jakarta.validation.Valid; // <-- IMPORT NECESARIO PARA LAS VALIDACIONES
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/categorias")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"}) // Vital para que React se conecte sin errores
public class CategoriaController {

    private final CategoriaService categoriaService;

    public CategoriaController(CategoriaService categoriaService) {
        this.categoriaService = categoriaService;
    }

    // =================================================================================
    //  BLINDAJE 1: Evitar que un inquilino cree categorías en la cuenta de otro
    // =================================================================================
    @PostMapping
    public ResponseEntity<?> crearCategoria(
            @Valid @RequestBody Categoria categoria, // <-- @Valid ACTIVA EL ESCUDO
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (categoria.getEmpresa() == null || !categoria.getEmpresa().getId().toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: ID de empresa inválido o intento de manipulación de tenant."));
        }

        Categoria nuevaCategoria = categoriaService.crearCategoria(categoria);
        return new ResponseEntity<>(nuevaCategoria, HttpStatus.CREATED);
    }

    // =================================================================================
    //  BLINDAJE 2: Evitar que un inquilino liste (espíe) las categorías de otro
    // =================================================================================
    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<?> listarCategorias(
            @PathVariable UUID empresaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver las categorías de esta empresa."));
        }

        return ResponseEntity.ok(categoriaService.listarCategoriasPorEmpresa(empresaId));
    }

    // =================================================================================
    //  ENLACE DE SEGURIDAD 3: Actualizar Categoría
    // =================================================================================
    @PutMapping("/{id}")
    public ResponseEntity<?> actualizarCategoria(
            @PathVariable UUID id, 
            @Valid @RequestBody Categoria categoria, // <-- @Valid ACTIVA EL ESCUDO
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            Categoria categoriaActualizada = categoriaService.actualizarCategoria(id, categoria, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.ok(categoriaActualizada);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    // =================================================================================
    //  ENLACE DE SEGURIDAD 4: Eliminar Categoría
    // =================================================================================
    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminarCategoria(
            @PathVariable UUID id,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            categoriaService.eliminarCategoria(id, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }
}