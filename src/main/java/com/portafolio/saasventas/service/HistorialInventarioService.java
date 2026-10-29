package com.portafolio.saasventas.service;

import com.portafolio.saasventas.entity.HistorialInventario;
import com.portafolio.saasventas.repository.HistorialInventarioRepository;
import com.portafolio.saasventas.repository.ProductoRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class HistorialInventarioService {

    private final HistorialInventarioRepository historialRepository;
    private final ProductoRepository productoRepository; // INYECTADO PARA EL ADN CRUZADO

    public HistorialInventarioService(HistorialInventarioRepository historialRepository, 
                                      ProductoRepository productoRepository) {
        this.historialRepository = historialRepository;
        this.productoRepository = productoRepository;
    }

    public HistorialInventario registrarMovimiento(HistorialInventario historial) {
        
        // =========================================================================
        //  VALIDACIÓN DE ADN CRUZADO
        // Aseguramos que el producto al que le van a alterar el stock realmente 
        // pertenezca a la empresa que está haciendo la petición.
        // =========================================================================
        UUID empresaId = historial.getEmpresa().getId();
        UUID productoId = historial.getProducto().getId();
        
        productoRepository.findByIdAndEmpresaId(productoId, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: El producto no existe o pertenece a la competencia. Movimiento abortado."));

        // En la industria, los registros de auditoría jamás se borran ni se actualizan, solo se insertan
        return historialRepository.save(historial);
    }
    
    public Iterable<HistorialInventario> verKardexDeProducto(UUID empresaId, UUID productoId) {
        // Al usar el método "AndEmpresaId", el propio repositorio hace el bloqueo de seguridad
        return historialRepository.findByEmpresaIdAndProductoId(empresaId, productoId);
    }
}