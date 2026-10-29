package com.portafolio.saasventas.service;

import com.portafolio.saasventas.dto.*;
import com.portafolio.saasventas.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DashboardService {

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private DetalleVentaRepository detalleVentaRepository;

    private String obtenerNombreMesCorto(int mes) {
        String[] meses = {"Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"};
        return meses[mes - 1];
    }

    public DashboardDTO obtenerEstadisticas(UUID empresaId, String filtro) {
        LocalDate hoy = LocalDate.now();
        LocalDateTime inicioPeriodo;
        LocalDateTime finPeriodo = LocalDateTime.of(hoy, LocalTime.MAX);
        
        int diasMultiplicador = 1;

        // Configuración de la máquina del tiempo
        if ("ano".equals(filtro)) {
            inicioPeriodo = LocalDateTime.of(hoy.withDayOfYear(1), LocalTime.MIN);
            diasMultiplicador = hoy.getDayOfYear();
        } else if ("mes".equals(filtro)) {
            inicioPeriodo = LocalDateTime.of(hoy.withDayOfMonth(1), LocalTime.MIN);
            diasMultiplicador = hoy.getDayOfMonth();
        } else {
            // Últimos 7 días (por defecto)
            inicioPeriodo = LocalDateTime.of(hoy.minusDays(6), LocalTime.MIN);
            diasMultiplicador = 7;
        }

        // 1. Métricas Globales Dinámicas
        BigDecimal ingresos = ventaRepository.sumarIngresosPorEmpresaYFecha(empresaId, inicioPeriodo, finPeriodo);
        BigDecimal utilidad = detalleVentaRepository.calcularUtilidadNetaHoy(empresaId, inicioPeriodo, finPeriodo);
        BigDecimal capitalInvertidoTotal = productoRepository.calcularCapitalInvertidoTotal(empresaId);
        Long cantidadVentas = ventaRepository.contarVentasPorEmpresaYFecha(empresaId, inicioPeriodo, finPeriodo);
        Long stockBajo = productoRepository.contarProductosConStockCritico(empresaId); 
        Long totalProductos = productoRepository.countByEmpresaId(empresaId);

        if (ingresos == null) ingresos = BigDecimal.ZERO;
        if (utilidad == null) utilidad = BigDecimal.ZERO;
        if (capitalInvertidoTotal == null) capitalInvertidoTotal = BigDecimal.ZERO;

        // 2. Gráfica Inteligente (Se adapta al filtro)
        List<VentaDiariaDTO> graficoVentas = new ArrayList<>();
        
        if ("ano".equals(filtro)) {
            for (int i = 1; i <= 12; i++) {
                LocalDateTime inicioMes = LocalDateTime.of(hoy.withMonth(i).withDayOfMonth(1), LocalTime.MIN);
                LocalDateTime finMes = LocalDateTime.of(hoy.withMonth(i).with(java.time.temporal.TemporalAdjusters.lastDayOfMonth()), LocalTime.MAX);
                
                BigDecimal totalMes = BigDecimal.ZERO;
                if (!inicioMes.isAfter(finPeriodo)) {
                     totalMes = ventaRepository.sumarIngresosPorEmpresaYFecha(empresaId, inicioMes, finMes);
                     if (totalMes == null) totalMes = BigDecimal.ZERO;
                }
                
                VentaDiariaDTO dto = new VentaDiariaDTO();
                dto.setDia(obtenerNombreMesCorto(i));
                dto.setTotal(totalMes);
                graficoVentas.add(dto);
            }
        } else if ("mes".equals(filtro)) {
            int lengthOfMonth = hoy.lengthOfMonth();
            for (int i = 1; i <= lengthOfMonth; i++) {
                LocalDateTime inicioDia = LocalDateTime.of(hoy.withDayOfMonth(i), LocalTime.MIN);
                LocalDateTime finDia = LocalDateTime.of(hoy.withDayOfMonth(i), LocalTime.MAX);
                
                BigDecimal totalDia = BigDecimal.ZERO;
                if (!inicioDia.isAfter(finPeriodo)) { 
                    totalDia = ventaRepository.sumarIngresosPorEmpresaYFecha(empresaId, inicioDia, finDia);
                    if (totalDia == null) totalDia = BigDecimal.ZERO;
                }
                
                VentaDiariaDTO dto = new VentaDiariaDTO();
                dto.setDia(i + " " + obtenerNombreMesCorto(hoy.getMonthValue()));
                dto.setTotal(totalDia);
                graficoVentas.add(dto);
            }
        } else {
            // Últimos 7 días
            String[] nombresDias = {"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"};
            for (int i = 6; i >= 0; i--) {
                LocalDate fecha = hoy.minusDays(i);
                LocalDateTime inicioDia = fecha.atTime(LocalTime.MIN);
                LocalDateTime finDia = fecha.atTime(LocalTime.MAX);
                
                BigDecimal totalDia = ventaRepository.sumarIngresosPorEmpresaYFecha(empresaId, inicioDia, finDia);
                if (totalDia == null) totalDia = BigDecimal.ZERO;
                
                String nombreDia = nombresDias[fecha.getDayOfWeek().getValue() - 1];
                
                VentaDiariaDTO dto = new VentaDiariaDTO();
                dto.setDia(nombreDia);
                dto.setTotal(totalDia);
                graficoVentas.add(dto);
            }
        }

        // 3. Rendimiento por Áreas adaptado al tiempo
        List<TopProductoDTO> top5 = detalleVentaRepository.buscarTopProductosPorEmpresa(empresaId, PageRequest.of(0, 5));
        List<CategoriaStatsDTO> statsCategorias = productoRepository.obtenerEstadisticasPorCategoria(empresaId);
        List<CategoriaVentasDTO> ventasCategorias = detalleVentaRepository.obtenerVentasHoyPorCategoria(empresaId, inicioPeriodo, finPeriodo);
        
        List<Map<String, Object>> rendimientoAreas = new ArrayList<>();

        for (CategoriaStatsDTO stat : statsCategorias) {
            Map<String, Object> areaMap = new HashMap<>();
            areaMap.put("categoria", stat.getCategoria());
            areaMap.put("totalProductos", stat.getTotalProductos());
            
            BigDecimal capitalArea = stat.getCapitalInvertido() != null ? stat.getCapitalInvertido() : BigDecimal.ZERO;
            areaMap.put("capitalInvertido", capitalArea);
            
            BigDecimal ventasArea = BigDecimal.ZERO;
            for (CategoriaVentasDTO vc : ventasCategorias) {
                if (vc.getCategoria().equals(stat.getCategoria())) {
                    ventasArea = vc.getVentasHoy();
                    break;
                }
            }
            areaMap.put("ventasHoy", ventasArea); 
            
            // Meta del periodo: Meta diaria multiplicada por los días transcurridos
            BigDecimal metaPeriodo = capitalArea.multiply(new BigDecimal("0.05")).multiply(new BigDecimal(diasMultiplicador));
            if (metaPeriodo.compareTo(BigDecimal.ZERO) == 0) {
                metaPeriodo = new BigDecimal("10.00").multiply(new BigDecimal(diasMultiplicador)); 
            }
            
            areaMap.put("metaDiaria", metaPeriodo);
            areaMap.put("estado", ventasArea.compareTo(metaPeriodo) >= 0 ? "positivo" : "negativo");

            rendimientoAreas.add(areaMap);
        }

        // 4. Llenar y Enviar
        DashboardDTO stats = new DashboardDTO();
        stats.setIngresosHoy(ingresos); 
        stats.setUtilidadHoy(utilidad);
        stats.setCapitalInvertidoTotal(capitalInvertidoTotal);
        stats.setCantidadVentasHoy(cantidadVentas);
        stats.setProductosStockBajo(stockBajo);
        stats.setTotalProductos(totalProductos != null ? totalProductos : 0L);
        stats.setTopProductos(top5); 
        stats.setVentasSemana(graficoVentas); 
        stats.setRendimientoAreas(rendimientoAreas);

        return stats;
    }
}
