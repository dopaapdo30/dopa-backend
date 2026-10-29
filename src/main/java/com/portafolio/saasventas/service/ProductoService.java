package com.portafolio.saasventas.service;

import com.portafolio.saasventas.dto.MovimientoInventarioDTO;
import com.portafolio.saasventas.entity.HistorialInventario;
import com.portafolio.saasventas.entity.Producto;
import com.portafolio.saasventas.entity.Usuario;
import com.portafolio.saasventas.repository.HistorialInventarioRepository;
import com.portafolio.saasventas.repository.ProductoRepository;
import com.portafolio.saasventas.repository.UsuarioRepository;
import org.springframework.security.core.context.SecurityContextHolder; // 🔥 IMPORT DE SEGURIDAD
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final HistorialInventarioRepository historialRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService; // 🔥 INYECCIÓN DE AUDITORÍA

    public ProductoService(ProductoRepository productoRepository, 
                           HistorialInventarioRepository historialRepository,
                           UsuarioRepository usuarioRepository,
                           AuditoriaService auditoriaService) { // 🔥 AGREGADO AL CONSTRUCTOR
        this.productoRepository = productoRepository;
        this.historialRepository = historialRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public Producto registrarProducto(Producto producto) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        Integer maxSku = productoRepository.findMaxSkuByEmpresaId(producto.getEmpresa().getId());
        int nuevoSku = (maxSku != null) ? maxSku + 1 : 10001;
        producto.setSku(String.valueOf(nuevoSku));
        
        Producto guardado = productoRepository.save(producto);

        // 🔥 AUDITORÍA: PRODUCTO CREADO
        auditoriaService.registrarAccion(
            guardado.getEmpresa().getId(), 
            actor, 
            "PRODUCTO_CREADO", 
            "Se creó el producto '" + guardado.getNombre() + "' con SKU " + guardado.getSku() + " y precio S/" + guardado.getPrecioVenta()
        );

        return guardado;
    }

    public List<Producto> listarPorEmpresa(UUID empresaId) {
        return productoRepository.findByEmpresaId(empresaId);
    }

    public List<Producto> listarPorCategoria(UUID empresaId, UUID categoriaId) {
        return productoRepository.findByEmpresaIdAndCategoriaId(empresaId, categoriaId);
    }

    // =========================================================================
    // 🔥 BLINDAJE INTERNO: Alteración de Stock (Kardex)
    // =========================================================================
    @Transactional
    public Producto registrarMovimiento(UUID productoId, UUID empresaId, MovimientoInventarioDTO dto) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        // "Doble Verificación"
        Producto producto = productoRepository.findByIdAndEmpresaId(productoId, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: Producto no encontrado o pertenece a otra empresa."));
                
        Usuario usuario = usuarioRepository.findById(dto.getUsuarioId())
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        int stockAnterior = producto.getStockActual();

        // 1. Modificamos el Stock
        if ("ENTRADA".equalsIgnoreCase(dto.getTipoMovimiento())) {
            producto.setStockActual(stockAnterior + dto.getCantidad());
        } else if ("SALIDA".equalsIgnoreCase(dto.getTipoMovimiento())) {
            if (stockAnterior < dto.getCantidad()) {
                throw new RuntimeException("No hay suficiente stock para retirar esa cantidad.");
            }
            producto.setStockActual(stockAnterior - dto.getCantidad());
        } else {
            throw new RuntimeException("Tipo de movimiento inválido");
        }

        // 2. Guardamos el producto actualizado
        Producto productoActualizado = productoRepository.save(producto);

        // 3. Creamos el registro inmutable en el Kardex
        HistorialInventario historial = new HistorialInventario();
        historial.setEmpresa(producto.getEmpresa());
        historial.setProducto(producto);
        historial.setUsuario(usuario);
        historial.setTipoMovimiento(dto.getTipoMovimiento().toUpperCase());
        historial.setCantidad(dto.getCantidad());
        historial.setMotivo(dto.getMotivo());
        historial.setFechaRegistro(LocalDateTime.now());
        
        historialRepository.save(historial);

        // 🔥 AUDITORÍA: AJUSTE DE KARDEX
        auditoriaService.registrarAccion(
            empresaId, 
            actor, 
            "AJUSTE_STOCK", 
            "Producto: " + producto.getNombre() + " | Movimiento: " + dto.getTipoMovimiento() + " (" + dto.getCantidad() + ") | Stock: " + stockAnterior + " -> " + producto.getStockActual()
        );

        return productoActualizado;
    }

    public List<HistorialInventario> obtenerKardexProducto(UUID productoId) {
        return historialRepository.findByProductoIdOrderByFechaRegistroDesc(productoId);
    }

    // =========================================================================
    // 🔥 BLINDAJE INTERNO: Actualización de datos del producto
    // =========================================================================
    @Transactional
    public Producto actualizarProducto(UUID id, Producto productoActualizado, UUID empresaId) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        // "Doble Verificación"
        Producto productoExistente = productoRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: Bloqueo activo. El producto que intentas actualizar no pertenece a tu empresa."));

        // 🔥 AUDITORÍA: VERIFICAR CAMBIO DE PRECIO
        if (productoExistente.getPrecioVenta().compareTo(productoActualizado.getPrecioVenta()) != 0) {
            auditoriaService.registrarAccion(
                empresaId, 
                actor, 
                "PRECIO_MODIFICADO", 
                "Producto: " + productoExistente.getNombre() + " | Precio Venta: S/" + productoExistente.getPrecioVenta() + " -> S/" + productoActualizado.getPrecioVenta()
            );
        }

        productoExistente.setNombre(productoActualizado.getNombre());
        productoExistente.setPrecioCompra(productoActualizado.getPrecioCompra());
        productoExistente.setPrecioVenta(productoActualizado.getPrecioVenta());
        productoExistente.setStockMinimo(productoActualizado.getStockMinimo());
        productoExistente.setCategoria(productoActualizado.getCategoria());
        productoExistente.setCodigoBarras(productoActualizado.getCodigoBarras());

        return productoRepository.save(productoExistente);
    }

    // =========================================================================
    // 🔥 BLINDAJE INTERNO: Eliminación de producto
    // =========================================================================
    @Transactional
    public void eliminarProducto(UUID id, UUID empresaId) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        // "Doble Verificación"
        Producto productoExistente = productoRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: Bloqueo activo. No puedes eliminar un producto de otra empresa."));
        
        String nombreProducto = productoExistente.getNombre();
        productoRepository.delete(productoExistente); // Borramos el objeto que ya validamos que es tuyo

        // 🔥 AUDITORÍA: PRODUCTO ELIMINADO
        auditoriaService.registrarAccion(
            empresaId, 
            actor, 
            "PRODUCTO_ELIMINADO", 
            "Se eliminó el producto: " + nombreProducto + " del sistema."
        );
    }

    public Map<String, Object> obtenerMetricasDashboard(UUID empresaId) {
        Long totalProductos = productoRepository.countByEmpresaId(empresaId);
        Double capitalInvertido = productoRepository.calcularCapitalInvertido(empresaId);
        Long productosBajoStock = productoRepository.contarProductosConBajoStock(empresaId);

        Map<String, Object> metricas = new HashMap<>();
        metricas.put("totalProductos", totalProductos);
        metricas.put("capitalInvertido", capitalInvertido);
        metricas.put("productosBajoStock", productosBajoStock);
        
        return metricas;
    }
}
