package com.farmared.servicio;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.DatosReporteVentas;
import com.farmared.servicio.dto.Pagina;

@Service
public class ReporteVentasService {

    private final VentaRepository ventas;

    public ReporteVentasService(VentaRepository ventas) {
        this.ventas = ventas;
    }

    /** La fecha final se incluye usando el inicio del día siguiente como límite exclusivo. */
    @Transactional(readOnly = true)
    public Pagina<DatosReporteVentas> consultar(LocalDate desde, LocalDate hasta, int pagina, int tamanio) {
        if (desde == null || hasta == null) {
            throw new DatoInvalidoException("fechas", "La fecha inicial y la fecha final son obligatorias.");
        }
        if (desde.isAfter(hasta)) {
            throw new DatoInvalidoException("fechaDesde", "La fecha inicial no puede ser posterior a la fecha final.");
        }
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        var resultado = ventas.buscarReportePorSucursal(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay(),
                Estado.REGISTRADA, PageRequest.of(paginaSegura, tamanioSeguro))
                .map(reporte -> new DatosReporteVentas(reporte.sucursalId(), reporte.sucursal(),
                        reporte.cantidadVentas(), reporte.total()));
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }
}
