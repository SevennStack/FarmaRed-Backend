package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.CambioEstadoTraslado;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Traslado;
import com.farmared.dominio.modelo.Traslado.LoteMovido;
import com.farmared.repositorio.CambioEstadoTrasladoRepository;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.TrasladoReporte;
import com.farmared.repositorio.TrasladoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosCambioEstadoTraslado;
import com.farmared.servicio.dto.DatosReporteTraslado;
import com.farmared.servicio.dto.DatosTraslado;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.RechazoTraslado;
import com.farmared.servicio.dto.SolicitudTraslado;
import com.farmared.servicio.dto.UsuarioActual;

@Service
public class TrasladoService {

    private static final List<EstadoTraslado> ESTADOS_PENDIENTES = List.of(EstadoTraslado.SOLICITADO,
            EstadoTraslado.APROBADO, EstadoTraslado.ENVIADO);

    private final TrasladoRepository traslados;
    private final CambioEstadoTrasladoRepository cambios;
    private final LoteRepository lotes;
    private final ProductoRepository productos;
    private final SucursalRepository sucursales;
    private final UsuarioRepository usuarios;
    private final PermisoService permisos;
    private final Clock reloj;

    public TrasladoService(TrasladoRepository traslados, CambioEstadoTrasladoRepository cambios, LoteRepository lotes,
            ProductoRepository productos, SucursalRepository sucursales, UsuarioRepository usuarios,
            PermisoService permisos, Clock reloj) {
        this.traslados = traslados;
        this.cambios = cambios;
        this.lotes = lotes;
        this.productos = productos;
        this.sucursales = sucursales;
        this.usuarios = usuarios;
        this.permisos = permisos;
        this.reloj = reloj;
    }

    /** El destino es la sucursal del gerente. Solicitar no aparta ni mueve existencias. */
    @Transactional
    public DatosTraslado solicitar(SolicitudTraslado datos, UsuarioActual usuario) {
        Sucursal destino = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, destino);
        Sucursal origen = sucursales.findById(datos.origenId())
                .orElseThrow(() -> new DatoInvalidoException("origenId", "La sucursal de origen no existe."));
        Producto producto = productos.findById(datos.productoId())
                .orElseThrow(() -> new DatoInvalidoException("productoId", "El producto elegido no existe."));
        producto.exigirActivo();
        Traslado traslado = new Traslado(datos.cantidad().intValueExact(), producto, origen, destino);
        exigirExistencia(traslado);
        Traslado guardado = traslados.save(traslado);
        registrarCambio(guardado, usuario);
        return new DatosTraslado(guardado);
    }

    /** Traslados por aprobar o rechazar que salen de la sucursal del gerente, primero el más antiguo. */
    @Transactional(readOnly = true)
    public Pagina<DatosTraslado> consultarSolicitudes(UsuarioActual usuario, int pagina, int tamanio) {
        Sucursal origen = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, origen);
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        var resultado = traslados.findByOrigenIdAndEstado(origen.getId(), EstadoTraslado.SOLICITADO,
                PageRequest.of(paginaSegura, tamanioSeguro, Sort.by("id"))).map(DatosTraslado::new);
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    /** Solicitudes creadas por la sucursal del gerente, incluyendo su estado y motivo de rechazo. */
    @Transactional(readOnly = true)
    public Pagina<DatosTraslado> consultarMisSolicitudes(UsuarioActual usuario, int pagina, int tamanio) {
        Sucursal destino = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, destino);
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        var resultado = traslados.findByDestinoId(destino.getId(),
                PageRequest.of(paginaSegura, tamanioSeguro, Sort.by("id").descending())).map(DatosTraslado::new);
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    /** Consulta traslados de cualquier estado y filtra opcionalmente por su última actualización. */
    @Transactional(readOnly = true)
    public Pagina<DatosReporteTraslado> consultarReporte(List<EstadoTraslado> estados, LocalDate desde,
            LocalDate hasta, int pagina, int tamanio) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new DatoInvalidoException("fechaDesde", "La fecha inicial no puede ser posterior a la fecha final.");
        }
        List<EstadoTraslado> estadosConsulta = estados == null || estados.isEmpty()
                ? ESTADOS_PENDIENTES
                : estados.stream().distinct().toList();
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        LocalDateTime fechaDesde = desde == null ? ahora : desde.atStartOfDay();
        LocalDateTime fechaHasta = hasta == null ? ahora : hasta.atTime(LocalTime.MAX);
        var resultado = traslados.buscarParaReporte(estadosConsulta, desde != null, fechaDesde, hasta != null,
                fechaHasta, PageRequest.of(paginaSegura, tamanioSeguro)).map(TrasladoService::crearDatosReporte);
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    /** Traslados aprobados que salen de la sucursal del bodeguero. */
    @Transactional(readOnly = true)
    public Pagina<DatosTraslado> consultarEnvios(UsuarioActual usuario, int pagina, int tamanio) {
        Sucursal origen = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, origen);
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        var resultado = traslados.findByOrigenIdAndEstado(origen.getId(), EstadoTraslado.APROBADO,
                PageRequest.of(paginaSegura, tamanioSeguro, Sort.by("id"))).map(DatosTraslado::new);
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    /** Traslados enviados hacia la sucursal del bodeguero, primero el más antiguo. */
    @Transactional(readOnly = true)
    public Pagina<DatosTraslado> consultarRecepciones(UsuarioActual usuario, int pagina, int tamanio) {
        Sucursal destino = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, destino);
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        var resultado = traslados.findByDestinoIdAndEstado(destino.getId(), EstadoTraslado.ENVIADO,
                PageRequest.of(paginaSegura, tamanioSeguro, Sort.by("id"))).map(DatosTraslado::new);
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    private static DatosReporteTraslado crearDatosReporte(TrasladoReporte traslado) {
        return new DatosReporteTraslado(traslado.id(), traslado.productoId(), traslado.producto(), traslado.origenId(),
                traslado.origen(), traslado.destinoId(), traslado.destino(), traslado.cantidad(), traslado.estado(),
                traslado.ultimaActualizacion());
    }

    /** Consulta cronológicamente las transiciones registradas para un traslado. */
    @Transactional(readOnly = true)
    public List<DatosCambioEstadoTraslado> consultarHistorial(Long id) {
        if (!traslados.existsById(id)) {
            throw new NoEncontradoException("El traslado no existe.");
        }
        return cambios.findByTraslado_IdOrderByFechaHoraAsc(id).stream()
                .map(DatosCambioEstadoTraslado::new)
                .toList();
    }

    /** La existencia se comprueba otra vez, porque pudo bajar desde la solicitud. */
    @Transactional
    public DatosTraslado aprobar(Long id, UsuarioActual usuario) {
        Traslado traslado = buscarEnOrigen(id, usuario);
        traslado.exigirSolicitado();
        exigirExistencia(traslado);
        traslado.aprobar();
        registrarCambio(traslado, usuario);
        return new DatosTraslado(traslado);
    }

    @Transactional
    public DatosTraslado rechazar(Long id, RechazoTraslado datos, UsuarioActual usuario) {
        Traslado traslado = buscarEnOrigen(id, usuario);
        traslado.rechazar(datos.motivo());
        registrarCambio(traslado, usuario);
        return new DatosTraslado(traslado);
    }

    @Transactional
    public DatosTraslado enviar(Long id, UsuarioActual usuario) {
        Traslado traslado = buscarEnOrigen(id, usuario);
        traslado.enviar();
        registrarCambio(traslado, usuario);
        return new DatosTraslado(traslado);
    }

    /** Descuenta en el origen y suma en el destino en la misma transacción (RN-18, SUP-10). */
    @Transactional
    public DatosTraslado recibir(Long id, UsuarioActual usuario) {
        Traslado traslado = buscarParaCambiarEstado(id);
        permisos.exigirSucursal(usuario, traslado.getDestino());
        traslado.exigirEnviado();
        traslado.recibir(moverExistencias(traslado));
        registrarCambio(traslado, usuario);
        return new DatosTraslado(traslado);
    }

    /** Toma primero los lotes vigentes que vencen antes (SUP-11). La existencia se mide ya bloqueada. */
    private Set<LoteMovido> moverExistencias(Traslado traslado) {
        Producto producto = traslado.getProducto();
        Sucursal origen = traslado.getOrigen();
        LocalDate hoy = LocalDate.now(reloj);
        List<Lote> bloqueados = lotes.buscarParaTrasladar(producto.getId(), origen.getId(),
                traslado.getDestino().getId());
        List<Lote> disponibles = bloqueados.stream()
                .filter(lote -> lote.getSucursal().getId().equals(origen.getId()))
                .filter(lote -> lote.getCantidad() > 0 && !lote.getFechaVencimiento().isBefore(hoy))
                .toList();
        long existencia = disponibles.stream().mapToLong(Lote::getCantidad).sum();
        if (traslado.getCantidad() > existencia) {
            throw new ExistenciaInsuficienteException(producto.getNombre(), origen.getNombre(), existencia);
        }
        List<Lote> enDestino = bloqueados.stream()
                .filter(lote -> lote.getSucursal().getId().equals(traslado.getDestino().getId()))
                .toList();
        Set<LoteMovido> movidos = new LinkedHashSet<>();
        int restante = traslado.getCantidad();
        for (Lote lote : disponibles) {
            if (restante == 0) {
                break;
            }
            int unidades = Math.min(restante, lote.getCantidad());
            Lote recibido = sumarEnDestino(lote, unidades, traslado.getDestino(), enDestino);
            lote.descontar(unidades);
            movidos.add(new LoteMovido(lote.getId(), recibido.getId(), unidades));
            restante -= unidades;
        }
        return movidos;
    }

    /** La base solo admite un lote por número, producto y sucursal: si ya existe, debe ser el mismo. */
    private Lote sumarEnDestino(Lote lote, int unidades, Sucursal destino, List<Lote> enDestino) {
        Lote existente = enDestino.stream()
                .filter(otro -> otro.getNumero().equalsIgnoreCase(lote.getNumero()))
                .findFirst().orElse(null);
        if (existente == null) {
            return lotes.save(lote.trasladarA(destino, unidades));
        }
        if (!existente.tieneLosMismosDatos(lote)) {
            throw new DatoDuplicadoException("Tu sucursal ya tiene el lote " + lote.getNumero()
                    + " de este producto con otro costo, vencimiento o proveedor.");
        }
        existente.recibir(unidades);
        return existente;
    }

    private Traslado buscarParaCambiarEstado(Long id) {
        return traslados.buscarParaCambiarEstado(id)
                .orElseThrow(() -> new NoEncontradoException("El traslado no existe."));
    }

    /** Decide el gerente del origen, porque la mercadería sale de su inventario (SUP-9). */
    private Traslado buscarEnOrigen(Long id, UsuarioActual usuario) {
        Traslado traslado = buscarParaCambiarEstado(id);
        permisos.exigirSucursal(usuario, traslado.getOrigen());
        return traslado;
    }

    private void registrarCambio(Traslado traslado, UsuarioActual usuario) {
        cambios.save(new CambioEstadoTraslado(traslado, usuarios.getReferenceById(usuario.id()),
                LocalDateTime.now(reloj).truncatedTo(ChronoUnit.SECONDS)));
    }

    /** La cantidad no puede superar la existencia del origen (RN-6). */
    private void exigirExistencia(Traslado traslado) {
        Producto producto = traslado.getProducto();
        Sucursal origen = traslado.getOrigen();
        long existencia = lotes.sumarCantidadVigente(producto.getId(), origen.getId(), LocalDate.now(reloj));
        if (traslado.getCantidad() > existencia) {
            throw new ExistenciaInsuficienteException(producto.getNombre(), origen.getNombre(), existencia);
        }
    }

    private Sucursal buscarSucursal(Long id) {
        if (id == null) {
            throw new DatoInvalidoException("sucursalId", "Tu usuario no tiene una sucursal asignada.");
        }
        return sucursales.findById(id)
                .orElseThrow(() -> new NoEncontradoException("La sucursal no existe."));
    }
}
