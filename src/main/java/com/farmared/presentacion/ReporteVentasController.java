package com.farmared.presentacion;

import java.time.LocalDate;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.ReporteVentasService;
import com.farmared.servicio.dto.DatosReporteVentas;
import com.farmared.servicio.dto.Pagina;

@RestController
@RequestMapping("/reportes/ventas")
@PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
public class ReporteVentasController {

    private final ReporteVentasService reportes;

    public ReporteVentasController(ReporteVentasService reportes) {
        this.reportes = reportes;
    }

    @GetMapping
    public Pagina<DatosReporteVentas> consultar(
            @RequestParam(name = "fechaDesde") LocalDate fechaDesde,
            @RequestParam(name = "fechaHasta") LocalDate fechaHasta,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return reportes.consultar(fechaDesde, fechaHasta, pagina, tamanio);
    }
}
