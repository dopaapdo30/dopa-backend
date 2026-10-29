package com.portafolio.saasventas.controller;

import com.portafolio.saasventas.dto.MovimientoInventarioDTO;
import com.portafolio.saasventas.entity.HistorialInventario;
import com.portafolio.saasventas.entity.Producto;
import com.portafolio.saasventas.service.ProductoService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/productos")
@CrossOrigin(origins = {"http://localhost:5173", "http://localhost:3000"})
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(ProductoService productoService) {
        this.productoService = productoService;
    }

    @PostMapping
    public ResponseEntity<?> registrarProducto(
            @Valid @RequestBody Producto producto,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (producto.getEmpresa() == null || !producto.getEmpresa().getId().toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: ID de empresa inválido o intento de manipulación de tenant."));
        }

        Producto nuevoProducto = productoService.registrarProducto(producto);
        return new ResponseEntity<>(nuevoProducto, HttpStatus.CREATED); 
    }

    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<?> listarProductos(
            @PathVariable UUID empresaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: No tienes permiso para ver los productos de esta empresa."));
        }

        return ResponseEntity.ok(productoService.listarPorEmpresa(empresaId));
    }

    @GetMapping("/empresa/{empresaId}/categoria/{categoriaId}")
    public ResponseEntity<?> listarPorCategoria(
            @PathVariable UUID empresaId, 
            @PathVariable UUID categoriaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) {
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: Intento de acceso cruzado entre empresas bloqueado."));
        }

        return ResponseEntity.ok(productoService.listarPorCategoria(empresaId, categoriaId));
    }

    // =================================================================================
    //  ENLACE DE SEGURIDAD 1: Actualizar Producto
    // =================================================================================
    @PutMapping("/{id}")
    public ResponseEntity<?> actualizarProducto(
            @PathVariable UUID id, 
            @Valid @RequestBody Producto producto, // <-- @Valid ACTIVA EL ESCUDO AQUÍ
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            Producto productoActualizado = productoService.actualizarProducto(id, producto, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.ok(productoActualizado);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    // =================================================================================
    //  ENLACE DE SEGURIDAD 2: Eliminar Producto
    // =================================================================================
    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminarProducto(
            @PathVariable UUID id,
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            productoService.eliminarProducto(id, UUID.fromString(tokenEmpresaId));
            return ResponseEntity.noContent().build(); 
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/empresa/{empresaId}/metricas")
    public ResponseEntity<?> obtenerMetricasDashboard(
            @PathVariable UUID empresaId,
            @RequestAttribute("empresaId") String tokenEmpresaId) {
        
        if (!empresaId.toString().equals(tokenEmpresaId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Alerta de Seguridad: Acceso denegado a métricas ajenas."));
        }

        return ResponseEntity.ok(productoService.obtenerMetricasDashboard(empresaId));
    }

    // =================================================================================
    //  ENLACE DE SEGURIDAD 3: Mover Stock (Kardex)
    // =================================================================================
    @PostMapping("/{id}/movimientos")
    public ResponseEntity<?> registrarMovimiento(
            @PathVariable UUID id, 
            @Valid @RequestBody MovimientoInventarioDTO dto, // <-- @Valid ACTIVA EL ESCUDO AQUÍ
            @RequestAttribute("empresaId") String tokenEmpresaId) { 
        try {
            Producto actualizado = productoService.registrarMovimiento(id, UUID.fromString(tokenEmpresaId), dto);
            return ResponseEntity.ok(actualizado);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{id}/movimientos")
    public ResponseEntity<List<HistorialInventario>> obtenerHistorial(@PathVariable UUID id) {
        return ResponseEntity.ok(productoService.obtenerKardexProducto(id));
    }
}
