package com.portafolio.saasventas.service;

import com.portafolio.saasventas.controller.VentaController.VentaRequestDTO;
import com.portafolio.saasventas.entity.DetalleVenta;
import com.portafolio.saasventas.entity.Empresa;
import com.portafolio.saasventas.entity.Producto;
import com.portafolio.saasventas.entity.Usuario;
import com.portafolio.saasventas.entity.Venta;
import com.portafolio.saasventas.repository.EmpresaRepository;
import com.portafolio.saasventas.repository.ProductoRepository;
import com.portafolio.saasventas.repository.UsuarioRepository;
import com.portafolio.saasventas.repository.VentaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class VentaService {

    private final VentaRepository ventaRepository;
    private final ProductoRepository productoRepository;
    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService; 
    
    // Inyectamos el manejador nativo para interactuar con la nueva tabla atómica
    @PersistenceContext
    private EntityManager entityManager;

    // NOTA: Hemos eliminado SunatService de aquí. La transacción se cerrará rapidísimo 
    // y el envío se hará de forma externa (Paso B).
    public VentaService(VentaRepository ventaRepository, 
                        ProductoRepository productoRepository,
                        EmpresaRepository empresaRepository, 
                        UsuarioRepository usuarioRepository,
                        AuditoriaService auditoriaService) { 
        this.ventaRepository = ventaRepository;
        this.productoRepository = productoRepository;
        this.empresaRepository = empresaRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    // 🔥 REGLAS SUNAT APLICADAS
    private void validarReglasSunat(String tipoComprobante, BigDecimal totalVenta, String docCliente, String nomCliente) {
        if ("BOLETA".equalsIgnoreCase(tipoComprobante)) {
            if (totalVenta.compareTo(new BigDecimal("700.00")) >= 0) {
                if (docCliente.equals("00000000") || nomCliente.equals("CLIENTES VARIOS")) {
                    throw new IllegalArgumentException("Regla SUNAT: Se requiere DNI y Nombre del cliente para Boletas a partir de S/ 700.");
                }
                if (docCliente.length() != 8) {
                    throw new IllegalArgumentException("Regla SUNAT: El DNI debe tener exactamente 8 dígitos.");
                }
            }
        } else if ("FACTURA".equalsIgnoreCase(tipoComprobante)) {
            if (docCliente == null || docCliente.length() != 11) {
                throw new IllegalArgumentException("Regla SUNAT: El RUC debe tener exactamente 11 dígitos para emitir una Factura.");
            }
        }
    }

    // 🔥 CORRELATIVO ATÓMICO (Evita comprobantes duplicados)
    private String generarSiguienteCorrelativo(UUID empresaId, String tipoComprobante) {
        String seriePrefix = tipoComprobante.equalsIgnoreCase("FACTURA") ? "F001" : "B001";
        
        // 1. Si la serie no existe en la tabla, la inserta en 0. Si ya existe, lo ignora de forma segura.
        entityManager.createNativeQuery(
            "INSERT INTO series_comprobantes (empresa_id, tipo_comprobante, serie, ultimo_numero) " +
            "VALUES (:empId, :tipo, :serie, 0) ON CONFLICT (empresa_id, tipo_comprobante, serie) DO NOTHING")
            .setParameter("empId", empresaId)
            .setParameter("tipo", tipoComprobante)
            .setParameter("serie", seriePrefix)
            .executeUpdate();

        // 2. Suma 1 y devuelve el nuevo número en la misma consulta, bloqueando la fila a otros cajeros
        Integer nuevoNumero = (Integer) entityManager.createNativeQuery(
            "UPDATE series_comprobantes SET ultimo_numero = ultimo_numero + 1 " +
            "WHERE empresa_id = :empId AND tipo_comprobante = :tipo AND serie = :serie " +
            "RETURNING ultimo_numero")
            .setParameter("empId", empresaId)
            .setParameter("tipo", tipoComprobante)
            .setParameter("serie", seriePrefix)
            .getSingleResult();

        return seriePrefix + "-" + String.format("%06d", nuevoNumero);
    }

    @Transactional 
    public Venta procesarVenta(VentaRequestDTO request, UUID tokenEmpresaId) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();
        boolean esPreventa = "PREVENTA".equalsIgnoreCase(request.getEstadoSunat());

        if (!request.getEmpresaId().equals(tokenEmpresaId)) {
            throw new RuntimeException("Alerta de Seguridad: Intento de fraude de inquilino detectado.");
        }

        Empresa empresa = empresaRepository.findById(tokenEmpresaId)
                .orElseThrow(() -> new RuntimeException("Empresa no encontrada"));
                
        Usuario usuario = usuarioRepository.findById(request.getUsuarioId())
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        if (!usuario.getEmpresa().getId().equals(tokenEmpresaId)) {
            throw new RuntimeException("Alerta de Seguridad: El usuario cajero no pertenece a esta empresa.");
        }

        // 1. Calcular Totales PRIMERO para validar reglas SUNAT
        BigDecimal totalVenta = request.getCostoFlete() != null ? request.getCostoFlete() : BigDecimal.ZERO;
        for (DetalleVenta item : request.getDetalles()) {
            Producto productoDB = productoRepository.findByIdAndEmpresaId(item.getProducto().getId(), tokenEmpresaId)
                    .orElseThrow(() -> new RuntimeException("Producto inválido o de otra empresa."));
            totalVenta = totalVenta.add(productoDB.getPrecioVenta().multiply(new BigDecimal(item.getCantidad())));
        }

        String docCliente = (request.getDocumentoCliente() == null || request.getDocumentoCliente().trim().isEmpty()) ? "00000000" : request.getDocumentoCliente().trim();
        String nomCliente = (request.getNombreCliente() == null || request.getNombreCliente().trim().isEmpty()) ? "CLIENTES VARIOS" : request.getNombreCliente().trim();

        if (!esPreventa) {
            validarReglasSunat(request.getTipoComprobante(), totalVenta, docCliente, nomCliente);
        }

        // 2. Armar Venta
        Venta nuevaVenta = new Venta();
        nuevaVenta.setEmpresa(empresa);
        nuevaVenta.setUsuario(usuario);
        
        if (request.getConsultorId() != null) {
            Usuario consultor = usuarioRepository.findById(request.getConsultorId()).orElse(null);
            if (consultor != null && !consultor.getEmpresa().getId().equals(tokenEmpresaId)) {
                 throw new RuntimeException("Alerta de Seguridad: El consultor no pertenece a esta empresa.");
            }
            nuevaVenta.setConsultor(consultor);
        }

        nuevaVenta.setMetodoPago(request.getMetodoPago());
        nuevaVenta.setTipoComprobante(request.getTipoComprobante());
        nuevaVenta.setTipoEntrega(request.getTipoEntrega() != null ? request.getTipoEntrega() : "DIRECTA");
        nuevaVenta.setDocumentoCliente(docCliente);
        nuevaVenta.setNombreCliente(nomCliente);

        if ("EFECTIVO".equalsIgnoreCase(request.getMetodoPago())) {
            nuevaVenta.setMontoRecibido(request.getMontoRecibido());
            nuevaVenta.setVuelto(request.getVuelto());
        }

        nuevaVenta.setDireccionEntrega(request.getDireccionEntrega());
        nuevaVenta.setReferenciaEntrega(request.getReferenciaEntrega());
        nuevaVenta.setFechaEntregaProgramada(request.getFechaEntregaProgramada());
        nuevaVenta.setTelefonoCliente(request.getTelefonoCliente());
        nuevaVenta.setDistritoEntrega(request.getDistritoEntrega());
        nuevaVenta.setEstadoSunat(esPreventa ? "PREVENTA" : "PENDIENTE"); // Queda rápido en PENDIENTE

        if (esPreventa) {
            String ticketAleatorio = String.format("%04d", new Random().nextInt(10000));
            nuevaVenta.setCodigoPreventa("PED-" + ticketAleatorio);
            nuevaVenta.setSerieCorrelativo("TICKET"); 
        } else {
            nuevaVenta.setSerieCorrelativo(generarSiguienteCorrelativo(empresa.getId(), request.getTipoComprobante()));
        }

        // 3. Procesar Stocks y Detalles
        BigDecimal baseImponible = totalVenta.divide(new BigDecimal("1.18"), 2, RoundingMode.HALF_UP);
        BigDecimal igv = totalVenta.subtract(baseImponible);

        nuevaVenta.setCostoFlete(request.getCostoFlete() != null ? request.getCostoFlete() : BigDecimal.ZERO);
        nuevaVenta.setOpGravadas(baseImponible);
        nuevaVenta.setIgv(igv);
        nuevaVenta.setTotal(totalVenta);

        for (DetalleVenta item : request.getDetalles()) {
            Producto productoDB = productoRepository.findByIdAndEmpresaId(item.getProducto().getId(), tokenEmpresaId).get();
            if (!esPreventa) {
                if (productoDB.getStockActual() < item.getCantidad()) {
                    throw new RuntimeException("Stock insuficiente para: " + productoDB.getNombre());
                }
                productoDB.setStockActual(productoDB.getStockActual() - item.getCantidad());
                productoRepository.save(productoDB);
            }

            DetalleVenta detalleFinal = new DetalleVenta();
            detalleFinal.setProducto(productoDB);
            detalleFinal.setCantidad(item.getCantidad());
            detalleFinal.setPrecioUnitario(productoDB.getPrecioVenta()); 
            detalleFinal.setSubtotal(productoDB.getPrecioVenta().multiply(new BigDecimal(item.getCantidad())));
            nuevaVenta.addDetalle(detalleFinal);
        }

        Venta ventaGuardada = ventaRepository.save(nuevaVenta);

        String tipoAccion = esPreventa ? "PREVENTA_CREADA" : "VENTA_CREADA";
        String docGenerado = esPreventa ? ventaGuardada.getCodigoPreventa() : ventaGuardada.getSerieCorrelativo();
        auditoriaService.registrarAccion(tokenEmpresaId, actor, tipoAccion, 
            "Generado: " + docGenerado + " | Monto Total: S/" + ventaGuardada.getTotal() + " | Cliente: " + nomCliente);

        // Retornamos de inmediato. La llamada a SUNAT se gestionará fuera de esta clase.
        return ventaGuardada;
    }

    public List<Venta> listarVentasPorEmpresa(UUID empresaId) {
        return ventaRepository.findByEmpresaId(empresaId);
    }

    public Venta buscarPreventaPorCodigo(String codigo, UUID empresaId) {
        return ventaRepository.findByCodigoPreventaAndEmpresaId(codigo.toUpperCase(), empresaId)
                .orElseThrow(() -> new RuntimeException("Ticket no encontrado"));
    }

    @Transactional
    public Venta cobrarPreventa(UUID ventaId, VentaRequestDTO request, UUID tokenEmpresaId) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        Venta venta = ventaRepository.findByIdAndEmpresaId(ventaId, tokenEmpresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: La venta no existe o es de otra empresa."));

        if (!"PREVENTA".equalsIgnoreCase(venta.getEstadoSunat())) {
            throw new RuntimeException("Este ticket ya fue procesado o anulado.");
        }

        Usuario cajeroReal = usuarioRepository.findById(request.getUsuarioId())
                .orElseThrow(() -> new RuntimeException("Cajero no encontrado"));
                
        if (!cajeroReal.getEmpresa().getId().equals(tokenEmpresaId)) {
            throw new RuntimeException("Alerta de Seguridad: El cajero no pertenece a esta empresa.");
        }

        // Validar reglas SUNAT contra el Total que se separó en la preventa
        String docCliente = (request.getDocumentoCliente() == null || request.getDocumentoCliente().trim().isEmpty()) ? "00000000" : request.getDocumentoCliente().trim();
        String nomCliente = (request.getNombreCliente() == null || request.getNombreCliente().trim().isEmpty()) ? "CLIENTES VARIOS" : request.getNombreCliente().trim();
        validarReglasSunat(request.getTipoComprobante(), venta.getTotal(), docCliente, nomCliente);

        venta.setUsuario(cajeroReal);
        venta.setMetodoPago(request.getMetodoPago());
        venta.setTipoComprobante(request.getTipoComprobante());
        venta.setDocumentoCliente(docCliente);
        venta.setNombreCliente(nomCliente);
        venta.setEstadoSunat("PENDIENTE");

        if (request.getTelefonoCliente() != null) venta.setTelefonoCliente(request.getTelefonoCliente());
        if (request.getDistritoEntrega() != null) venta.setDistritoEntrega(request.getDistritoEntrega());
        
        if ("EFECTIVO".equalsIgnoreCase(request.getMetodoPago())) {
            venta.setMontoRecibido(request.getMontoRecibido());
            venta.setVuelto(request.getVuelto());
        }
        
        for (DetalleVenta detalle : venta.getDetalles()) {
            Producto productoDB = detalle.getProducto();
            if (productoDB.getStockActual() < detalle.getCantidad()) {
                throw new RuntimeException("Stock insuficiente en almacén para: " + productoDB.getNombre());
            }
            productoDB.setStockActual(productoDB.getStockActual() - detalle.getCantidad());
            productoRepository.save(productoDB);
        }

        venta.setSerieCorrelativo(generarSiguienteCorrelativo(venta.getEmpresa().getId(), request.getTipoComprobante()));
        Venta ventaCobrada = ventaRepository.save(venta);

        auditoriaService.registrarAccion(tokenEmpresaId, actor, "PREVENTA_COBRADA", 
            "Ticket " + ventaCobrada.getCodigoPreventa() + " facturado como " + ventaCobrada.getSerieCorrelativo() + " | Total: S/" + ventaCobrada.getTotal());

        return ventaCobrada;
    }

    @Transactional
    public Venta anularVenta(UUID ventaId, UUID tokenEmpresaId) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();

        Venta venta = ventaRepository.findByIdAndEmpresaId(ventaId, tokenEmpresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: No puedes anular ventas de otra empresa."));

        if ("ANULADO".equalsIgnoreCase(venta.getEstadoSunat())) {
            throw new RuntimeException("Esta venta ya se encuentra anulada.");
        }

        // 🔥 T6: Bloqueo de anulación para comprobantes aceptados por SUNAT
        if ("ACEPTADO".equalsIgnoreCase(venta.getEstadoSunat())) {
            throw new RuntimeException("Regla de Negocio: No se puede anular un comprobante que ya fue ACEPTADO por SUNAT. Se requiere emitir una Nota de Crédito (Funcionalidad próxima).");
        }
        
        // Bloqueo adicional: Evitar anular mientras se está enviando a SUNAT
        if ("ENVIANDO".equalsIgnoreCase(venta.getEstadoSunat())) {
            throw new RuntimeException("El comprobante se está comunicando con SUNAT en este momento. Espere un momento e intente de nuevo.");
        }

        String comprobanteAnulado = venta.getSerieCorrelativo() != null ? venta.getSerieCorrelativo() : venta.getCodigoPreventa();
        
        venta.setEstadoSunat("ANULADO");
        venta.setEstadoDespacho("CANCELADO"); 
        venta.setFechaAnulacion(java.time.LocalDateTime.now()); 

        if (!"PREVENTA".equalsIgnoreCase(venta.getEstadoSunat())) {
            for (DetalleVenta detalle : venta.getDetalles()) {
                Producto productoDB = detalle.getProducto();
                productoDB.setStockActual(productoDB.getStockActual() + detalle.getCantidad());
                productoRepository.save(productoDB);
            }
        }

        Venta ventaAnulada = ventaRepository.save(venta);

        auditoriaService.registrarAccion(tokenEmpresaId, actor, "VENTA_ANULADA", 
            "Se anuló el comprobante " + comprobanteAnulado + " y se restituyó el stock al inventario.");

        return ventaAnulada;
    }

    public List<Venta> listarDespachosFiltros(UUID empresaId, String fechaInicio, String fechaFin, String estado) {
        LocalDate inicio = (fechaInicio != null && !fechaInicio.trim().isEmpty()) ? LocalDate.parse(fechaInicio) : null;
        LocalDate fin = (fechaFin != null && !fechaFin.trim().isEmpty()) ? LocalDate.parse(fechaFin) : inicio;

        List<Venta> ventas = ventaRepository.findByEmpresaId(empresaId);

        return ventas.stream()
            .filter(v -> v.getTipoEntrega() != null && 
                        (v.getTipoEntrega().equalsIgnoreCase("DESPACHO") || v.getTipoEntrega().equalsIgnoreCase("RETIRO")))
            .filter(v -> estado == null || estado.isEmpty() || estado.equalsIgnoreCase("TODOS") || estado.equalsIgnoreCase(v.getEstadoDespacho()))
            .filter(v -> {
                if (inicio == null) return true; 
                String fechaProg = v.getFechaEntregaProgramada();
                if (fechaProg == null || fechaProg.length() < 10) return false;
                
                try {
                    LocalDate fechaVenta = LocalDate.parse(fechaProg.substring(0, 10));
                    return !fechaVenta.isBefore(inicio) && !fechaVenta.isAfter(fin);
                } catch (DateTimeParseException e) {
                    return false; 
                }
            })
            .sorted((v1, v2) -> {
                String f1 = v1.getFechaEntregaProgramada() != null ? v1.getFechaEntregaProgramada() : "9999-99-99";
                String f2 = v2.getFechaEntregaProgramada() != null ? v2.getFechaEntregaProgramada() : "9999-99-99";
                return f1.compareTo(f2);
            })
            .collect(Collectors.toList());
    }

    @Transactional
    public Venta actualizarEstadoDespacho(UUID ventaId, String nuevoEstado, UUID tokenEmpresaId) {
        String actor = SecurityContextHolder.getContext().getAuthentication().getName();
        
        Venta venta = ventaRepository.findByIdAndEmpresaId(ventaId, tokenEmpresaId)
                .orElseThrow(() -> new RuntimeException("Alerta de Seguridad: La venta no existe o es de otra empresa."));
                
        String estadoAnterior = venta.getEstadoDespacho();
        venta.setEstadoDespacho(nuevoEstado.toUpperCase());
        
        Venta actualizada = ventaRepository.save(venta);
        
        String doc = venta.getSerieCorrelativo() != null ? venta.getSerieCorrelativo() : venta.getCodigoPreventa();
        auditoriaService.registrarAccion(tokenEmpresaId, actor, "ESTADO_LOGISTICA", 
            "Doc: " + doc + " | Estado: " + estadoAnterior + " -> " + nuevoEstado.toUpperCase());
            
        return actualizada;
    }
}
