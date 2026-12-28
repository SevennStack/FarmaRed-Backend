package com.farmared.presentacion;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.LoteService;
import com.farmared.servicio.TrasladoService;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.servicio.dto.DatosCambioEstadoTraslado;
import com.farmared.servicio.dto.DatosReporteLote;
import com.farmared.servicio.dto.DatosReporteTraslado;
import com.farmared.servicio.dto.Pagina;

@RestController
@RequestMapping("/reportes")
@PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
public class ReporteController {

    private final TrasladoService traslados;
    private final LoteService lotes;

    public ReporteController(TrasladoService traslados, LoteService lotes) {
        this.traslados = traslados;
        this.lotes = lotes;
    }

    /** Consulta traslados por estado y rango de fechas de su última actualización. */
    @GetMapping("/traslados")
    public Pagina<DatosReporteTraslado> consultarTraslados(
            @RequestParam(name = "estados", required = false) List<EstadoTraslado> estados,
            @RequestParam(name = "fechaDesde", required = false) LocalDate fechaDesde,
            @RequestParam(name = "fechaHasta", required = false) LocalDate fechaHasta,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return traslados.consultarReporte(estados, fechaDesde, fechaHasta, pagina, tamanio);
    }

    /** Consulta los cambios de estado de un traslado en orden cronológico. */
    @GetMapping("/traslados/{id}/historial")
    public List<DatosCambioEstadoTraslado> consultarHistorialTraslado(@PathVariable Long id) {
        return traslados.consultarHistorial(id);
    }

    /** Consulta los lotes por sucursal y fecha de vencimiento. Sin fechas, los que vencen en los próximos 30 días. */
    @GetMapping("/lotes-por-vencer")
    public Pagina<DatosReporteLote> consultarLotesPorVencer(
            @RequestParam(name = "sucursalId", required = false) Long sucursalId,
            @RequestParam(name = "fechaDesde", required = false) LocalDate fechaDesde,
            @RequestParam(name = "fechaHasta", required = false) LocalDate fechaHasta,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return lotes.consultarPorVencer(sucursalId, fechaDesde, fechaHasta, pagina, tamanio);
    }
}