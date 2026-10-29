package com.portafolio.saasventas.service;

import com.portafolio.saasventas.entity.Categoria;
import com.portafolio.saasventas.repository.CategoriaRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;

    public CategoriaService(CategoriaRepository categoriaRepository) {
        this.categoriaRepository = categoriaRepository;
    }

    public Categoria crearCategoria(Categoria categoria) {
        return categoriaRepository.save(categoria);
    }

    public List<Categoria> listarCategoriasPorEmpresa(UUID empresaId) {
        return categoriaRepository.findByEmpresaId(empresaId);
    }

    // =========================================================================
    //  BLINDAJE INTERNO: Actualización Segura
    // =========================================================================
    public Categoria actualizarCategoria(UUID id, Categoria categoriaDetalles, UUID empresaId) {
        // 1. "Doble Verificación": Buscamos la categoría cruzando ID + Empresa
        Categoria categoriaExistente = categoriaRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: La categoría no existe o estás intentando alterar datos de otra empresa."));

        // 2. Si la base de datos confirma que es tuya, procedemos a actualizar
        categoriaExistente.setNombre(categoriaDetalles.getNombre());
        categoriaExistente.setDescripcion(categoriaDetalles.getDescripcion());
        
        // 3. Guardamos los cambios
        return categoriaRepository.save(categoriaExistente);
    }

    // =========================================================================
    //  BLINDAJE INTERNO: Eliminación Segura
    // =========================================================================
    public void eliminarCategoria(UUID id, UUID empresaId) {
        // 1. "Doble Verificación" antes de borrar
        Categoria categoriaExistente = categoriaRepository.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: Bloqueo activo. No puedes eliminar una categoría de otra empresa."));

        // 2. Si es tuya, la borramos
        categoriaRepository.delete(categoriaExistente);
    }
}
