package com.farmared.servicio;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.CierreTurnoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.TotalVendidoFueraDeRangoException;
import com.farmared.dominio.modelo.CierreTurno;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.repositorio.CierreTurnoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.DatosTurno;
import com.farmared.servicio.dto.SolicitudCierreTurno;
import com.farmared.servicio.dto.UsuarioActual;

@Service
public class CierreTurnoService {

    private static final BigDecimal IMPORTE_MAXIMO = new BigDecimal("99999999.99");
    private static final String MENSAJE_EFECTIVO_INVALIDO =
            "El efectivo declarado debe ser un monto válido, mayor o igual a cero y con máximo dos decimales.";

    private final CierreTurnoRepository cierres;
    private final UsuarioRepository usuarios;
    private final VentaRepository ventas;
    private final Clock reloj;

    public CierreTurnoService(CierreTurnoRepository cierres, UsuarioRepository usuarios,
            VentaRepository ventas, Clock reloj) {
        this.cierres = cierres;
        this.usuarios = usuarios;
        this.ventas = ventas;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public DatosTurno consultar(UsuarioActual usuarioActual) {
        Usuario cajero = validarCajero(usuarios.findById(usuarioActual.id()).orElse(null), usuarioActual);
        var fecha = LocalDateTime.now(reloj).toLocalDate();
        return cierres.findByCajero_IdAndFecha(cajero.getId(), fecha)
                .map(DatosTurno::cerrado)
                .orElseGet(() -> DatosTurno.abierto(fecha));
    }

    @Transactional
    public DatosTurno cerrar(UsuarioActual usuarioActual, SolicitudCierreTurno solicitud) {
        BigDecimal efectivo = solicitud == null ? null : solicitud.efectivoDeclarado();
        validarEfectivo(efectivo);

        Usuario cajero = usuarios.buscarParaOperacionDeCaja(usuarioActual.id())
                .orElseThrow(() -> new OperacionNoPermitidaException("Tu sesión no permite cerrar el turno."));
        cajero = validarCajero(cajero, usuarioActual);

        // La fecha queda fijada una vez tomado el mismo bloqueo que usan las ventas.
        LocalDateTime ahora = LocalDateTime.now(reloj);
        var fecha = ahora.toLocalDate();
        if (cierres.existsByCajero_IdAndFecha(cajero.getId(), fecha)) {
            throw new CierreTurnoDuplicadoException();
        }

        BigDecimal total = ventas.totalVendidoDelDia(cajero.getId(), cajero.getSucursal().getId(),
                fecha.atStartOfDay(), fecha.plusDays(1).atStartOfDay(), Estado.REGISTRADA);
        if (total == null) {
            total = BigDecimal.ZERO;
        }
        if (total.signum() < 0 || total.compareTo(IMPORTE_MAXIMO) > 0) {
            throw new TotalVendidoFueraDeRangoException();
        }

        CierreTurno cierre = new CierreTurno(fecha, efectivo, total, cajero, cajero.getSucursal());
        try {
            return DatosTurno.cerrado(cierres.saveAndFlush(cierre));
        } catch (DataIntegrityViolationException error) {
            if (esRestriccionDeCierreDuplicado(error)) {
                throw new CierreTurnoDuplicadoException();
            }
            throw error;
        }
    }

    private Usuario validarCajero(Usuario cajero, UsuarioActual usuarioActual) {
        if (cajero == null || !cajero.isActivo() || cajero.getRol() != Rol.CAJERO
                || cajero.getSucursal() == null || usuarioActual.rol() != Rol.CAJERO
                || usuarioActual.sucursalId() == null
                || !cajero.getSucursal().getId().equals(usuarioActual.sucursalId())) {
            throw new OperacionNoPermitidaException("Tu sesión no permite operar la caja de esta sucursal.");
        }
        return cajero;
    }

    private static void validarEfectivo(BigDecimal efectivo) {
        if (efectivo == null || efectivo.signum() < 0 || efectivo.scale() > 2
                || efectivo.compareTo(IMPORTE_MAXIMO) > 0) {
            throw new DatoInvalidoException("efectivoDeclarado", MENSAJE_EFECTIVO_INVALIDO);
        }
    }

    private static boolean esRestriccionDeCierreDuplicado(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa.getMessage() != null && causa.getMessage().contains("uq_cierre_turno_cajero_fecha")) {
                return true;
            }
        }
        return false;
    }
}
