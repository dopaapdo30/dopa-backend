package com.portafolio.saasventas.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import com.portafolio.saasventas.entity.DetalleVenta;
import com.portafolio.saasventas.entity.Venta;
import com.portafolio.saasventas.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class HojaRutaPdfService {

    private final VentaRepository ventaRepository;
    private final AuditoriaService auditoriaService;

    public HojaRutaPdfService(VentaRepository ventaRepository, AuditoriaService auditoriaService) {
        this.ventaRepository = ventaRepository;
        this.auditoriaService = auditoriaService;
    }

    @Transactional 
    public byte[] generarPdf(UUID empresaId, String fechaInicio, String fechaFin, String actor) {
        try {
            ZoneId zonaLima = ZoneId.of("America/Lima");
            LocalDate inicio = (fechaInicio != null && !fechaInicio.trim().isEmpty()) ? LocalDate.parse(fechaInicio) : null;
            LocalDate fin = (fechaFin != null && !fechaFin.trim().isEmpty()) ? LocalDate.parse(fechaFin) : inicio;

            List<Venta> despachos = ventaRepository.findByEmpresaId(empresaId).stream()
                    .filter(v -> v.getTipoEntrega() != null && 
                                (v.getTipoEntrega().equalsIgnoreCase("DESPACHO") || v.getTipoEntrega().equalsIgnoreCase("RETIRO")))
                    .filter(v -> v.getEstadoSunat() != null && !v.getEstadoSunat().equalsIgnoreCase("ANULADO"))
                    .filter(v -> v.getEstadoDespacho() != null && !v.getEstadoDespacho().equalsIgnoreCase("CANCELADO"))
                    .filter(v -> {
                        if (inicio == null) return true; 
                        String fechaBd = v.getFechaEntregaProgramada();
                        if (fechaBd == null || fechaBd.length() < 10) return false;
                        
                        try {
                            LocalDate fechaVenta = LocalDate.parse(fechaBd.substring(0, 10));
                            return !fechaVenta.isBefore(inicio) && !fechaVenta.isAfter(fin);
                        } catch (DateTimeParseException e) {
                            return false; 
                        }
                    })
                    .sorted(Comparator.comparing(v -> v.getDistritoEntrega() == null ? "ZZZ" : v.getDistritoEntrega()))
                    .limit(100) 
                    .collect(Collectors.toList());

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4.rotate()); 

            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 9);

            Paragraph titulo = new Paragraph("HOJA DE RUTA LOGÍSTICA - " + (fechaInicio != null && !fechaInicio.isEmpty() ? fechaInicio : "HISTÓRICO"), titleFont);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingAfter(20);
            document.add(titulo);

            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{1.5f, 2f, 3f, 1.5f, 3.5f, 1.5f});

            String[] headers = {"Distrito", "Cliente / Tel", "Dirección / Ref", "Doc / Fecha", "Mercadería", "Estado Pago"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(java.awt.Color.LIGHT_GRAY);
                table.addCell(cell);
            }

            for (Venta v : despachos) {
                table.addCell(new Phrase(v.getDistritoEntrega() != null ? v.getDistritoEntrega() : "N/A", cellFont));
                
                String nombre = v.getNombreCliente() != null ? v.getNombreCliente() : "SIN NOMBRE";
                String tel = v.getTelefonoCliente() != null ? v.getTelefonoCliente() : "-";
                table.addCell(new Phrase(nombre + "\nTel: " + tel, cellFont));
                
                String dir = v.getDireccionEntrega() != null ? v.getDireccionEntrega() : "SIN DIRECCIÓN";
                String ref = v.getReferenciaEntrega() != null ? v.getReferenciaEntrega() : "-";
                table.addCell(new Phrase(dir + "\nRef: " + ref, cellFont));
                
                String doc = v.getSerieCorrelativo() != null ? v.getSerieCorrelativo() : (v.getCodigoPreventa() != null ? v.getCodigoPreventa() : "N/A");
                String fecha = v.getFechaEntregaProgramada() != null ? v.getFechaEntregaProgramada() : "N/A";
                table.addCell(new Phrase(doc + "\n" + fecha, cellFont));

                StringBuilder mercaderia = new StringBuilder();
                if (v.getDetalles() != null && !v.getDetalles().isEmpty()) {
                    for (DetalleVenta d : v.getDetalles()) {
                        String prod = (d.getProducto() != null && d.getProducto().getNombre() != null) ? d.getProducto().getNombre() : "Producto Desconocido";
                        mercaderia.append(d.getCantidad()).append("x ").append(prod).append("\n");
                    }
                } else {
                    mercaderia.append("Sin detalles");
                }
                table.addCell(new Phrase(mercaderia.toString(), cellFont));

                String metodo = v.getMetodoPago() != null ? v.getMetodoPago() : "NO ESPECIFICADO";
                String total = v.getTotal() != null ? v.getTotal().toString() : "0.00";
                
                String cobro = metodo.equalsIgnoreCase("EFECTIVO") 
                               ? "CONTRA ENTREGA\nCobrar: S/" + total 
                               : "PAGADO\n(" + metodo + ")";
                table.addCell(new Phrase(cobro, cellFont));
            }

            document.add(table);
            document.close();
            
            String actorReal = actor != null ? actor : "SISTEMA";
            auditoriaService.registrarAccion(empresaId, actorReal, "HOJA_RUTA_DESCARGADA", 
                "Generó PDF logístico. Registros impresos: " + despachos.size());

            return out.toByteArray();

        } catch (Exception e) {
            e.printStackTrace(); 
            throw new RuntimeException("Error crítico al generar el PDF: " + e.getMessage());
        }
    }
}