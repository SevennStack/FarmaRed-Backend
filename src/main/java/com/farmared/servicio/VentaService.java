package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.LotesVencidosException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.TarjetaAfiliacionNoRegistradaException;
import com.farmared.dominio.excepcion.TurnoCerradoException;
import com.farmared.dominio.modelo.Anulacion;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Receta;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.TarjetaAfiliacion;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta;
import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.repositorio.AnulacionRepository;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.RecetaRepository;
import com.farmared.repositorio.TarjetaAfiliacionRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.AnulacionRegistrada;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.DatosVenta;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.SolicitudAnulacion;
import com.farmared.servicio.dto.UsuarioActual;
import com.farmared.servicio.dto.VentaRegistrada;

@Service
public class VentaService {

    private final LoteRepository lotes;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final VentaRepository ventas;
    private final RecetaRepository recetas;
    private final TarjetaAfiliacionRepository tarjetas;
    private final AnulacionRepository anulaciones;
    private final PermisoService permisos;
    private final Clock reloj;

    public VentaService(LoteRepository lotes, ProductoRepository productos, UsuarioRepository usuarios,
            VentaRepository ventas, RecetaRepository recetas, TarjetaAfiliacionRepository tarjetas,
            AnulacionRepository anulaciones, PermisoService permisos, Clock reloj) {
        this.lotes = lotes;
        this.productos = productos;
        this.usuarios = usuarios;
        this.ventas = ventas;
        this.recetas = recetas;
        this.tarjetas = tarjetas;
        this.anulaciones = anulaciones;
        this.permisos = permisos;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<ProductoParaVenta> buscarProductos(UsuarioActual usuario, String texto) {
        if (usuario.sucursalId() == null) {
            throw new OperacionNoPermitidaException("Tu usuario no tiene una sucursal asignada.");
        }
        return lotes.buscarProductosParaVenta(usuario.sucursalId(), LocalDate.now(reloj), texto.strip()).stream()
                .map(producto -> new ProductoParaVenta(producto.getId(), producto.getCodigo(), producto.getNombre(),
                        producto.getPresentacion(), producto.getPrecio(), producto.getRequiereReceta(),
                        producto.getExistencia()))
                .toList();
    }

    @Transactional
    public VentaRegistrada confirmar(UsuarioActual usuario, ConfirmacionVenta solicitud) {
        if (solicitud.lineas().isEmpty()) {
            throw new DatoInvalidoException("lineas", "Agrega al menos un producto al carrito.");
        }
        var cantidades = new TreeMap<Long, Integer>();
        for (var linea : solicitud.lineas()) {
            if (cantidades.putIfAbsent(linea.productoId(), linea.cantidad().intValueExact()) != null) {
                throw new DatoInvalidoException("lineas", "Agrupa en una sola línea las unidades del mismo producto.");
            }
        }
        validarDatosAfiliacion(solicitud);

        Usuario cajero = usuarios.buscarParaOperacionDeCaja(usuario.id())
                .filter(persona -> persona.isActivo() && persona.getRol() == Rol.CAJERO
                        && persona.getSucursal() != null && persona.getSucursal().getId().equals(usuario.sucursalId()))
                .orElseThrow(() -> new OperacionNoPermitidaException("Tu sesión no permite registrar ventas."));
        LocalDateTime fechaHora = LocalDateTime.now(reloj);
        LocalDate hoy = fechaHora.toLocalDate();
        if (ventas.turnoCerrado(cajero.getId(), hoy)) {
            throw new TurnoCerradoException();
        }
        TarjetaAfiliacion tarjeta = Boolean.TRUE.equals(solicitud.clienteAfiliado())
                ? buscarOCrearTarjetaAfiliacion(solicitud.numeroTarjeta(),
                        Boolean.TRUE.equals(solicitud.registrarTarjetaNueva()))
                : null;

        Venta venta = new Venta(cajero, fechaHora);
        boolean requiereReceta = false;
        // Todas las confirmaciones adquieren los bloqueos por producto en el mismo orden.
        for (var linea : cantidades.entrySet()) {
            Long id = linea.getKey();
            Producto producto = productos.findById(id)
                    .orElseThrow(() -> new DatoInvalidoException("lineas", "El producto " + id + " ya no existe."));
            producto.exigirActivo();
            if (producto.isRequiereReceta()) {
                validarDatosReceta(solicitud);
                requiereReceta = true;
            }
            var lotesVendibles = lotes.buscarParaVenta(usuario.sucursalId(), id, hoy);
            if (lotesVendibles.isEmpty()
                    && lotes.existsBySucursal_IdAndProducto_IdAndFechaVencimientoBeforeAndCantidadGreaterThan(
                            usuario.sucursalId(), id, hoy, 0)) {
                throw new LotesVencidosException(producto.getNombre(), cajero.getSucursal().getNombre());
            }
            venta.agregar(producto, linea.getValue(), lotesVendibles);
        }
        if (tarjeta != null) {
            venta.aplicarDescuentoAfiliacion(tarjeta);
        }
        Venta registrada = ventas.save(venta);
        if (requiereReceta) {
            recetas.save(new Receta(registrada, solicitud.numeroColegiado(), solicitud.nombrePaciente()));
        }
        return new VentaRegistrada(registrada.getId(), registrada.getFechaHora(), registrada.getSubtotal(),
                registrada.getDescuento(), registrada.getTotal());
    }

    /** Anula venta y devuelve sus cantidades originales en la misma transacción. */
    @Transactional
    public AnulacionRegistrada anular(Long ventaId, SolicitudAnulacion solicitud, UsuarioActual usuarioActual) {
        String motivo = validarMotivo(solicitud == null ? null : solicitud.motivo());
        Usuario gerente = usuarios.findById(usuarioActual.id())
                .filter(persona -> persona.isActivo() && persona.getRol() == Rol.GERENTE
                        && persona.getSucursal() != null && usuarioActual.rol() == Rol.GERENTE)
                .orElseThrow(() -> new OperacionNoPermitidaException(
                        "Únicamente el gerente puede anular ventas."));

        Long cajeroId = ventas.buscarCajeroId(ventaId)
                .orElseThrow(() -> new NoEncontradoException("La venta no existe."));
        usuarios.buscarParaOperacionDeCaja(cajeroId)
                .orElseThrow(() -> new NoEncontradoException("El cajero de la venta no existe."));
        Venta venta = ventas.buscarParaAnular(ventaId)
                .orElseThrow(() -> new NoEncontradoException("La venta no existe."));
        if (!venta.getCajero().getId().equals(cajeroId)) {
            throw new DatoInvalidoException("ventaId", "El cajero de la venta cambió durante la anulación.");
        }
        permisos.exigirSucursal(usuarioActual, venta.getSucursal());
        if (!gerente.perteneceA(venta.getSucursal())) {
            throw new OperacionNoPermitidaException(
                    "No perteneces a la sucursal " + venta.getSucursal().getNombre() + ".");
        }
        if (venta.getEstado() != Estado.REGISTRADA) {
            venta.anular();
        }

        Map<Long, SalidaAcumulada> salidas = validarSalidas(venta);
        List<Lote> bloqueados = lotes.buscarParaRestaurar(salidas.keySet());
        if (bloqueados.size() != salidas.size()) {
            throw new DatoInvalidoException("ventaId", "No se encontraron todos los lotes originales de la venta.");
        }
        Map<Long, Lote> porId = new HashMap<>();
        for (Lote lote : bloqueados) {
            SalidaAcumulada salida = salidas.get(lote.getId());
            if (salida == null || !lote.getProducto().getId().equals(salida.productoId())
                    || !lote.getSucursal().getId().equals(venta.getSucursal().getId())) {
                throw new DatoInvalidoException("ventaId", "Un lote original no coincide con la venta.");
            }
            porId.put(lote.getId(), lote);
        }

        for (var salida : salidas.entrySet()) {
            porId.get(salida.getKey()).restaurar(salida.getValue().cantidad());
        }
        Anulacion anulacion = new Anulacion(venta, motivo,
                LocalDateTime.now(reloj).truncatedTo(ChronoUnit.SECONDS), gerente);
        venta.anular();
        anulaciones.save(anulacion);
        return new AnulacionRegistrada(anulacion);
    }

    /** Consulta únicamente ventas de la sucursal autenticada. */
    @Transactional(readOnly = true)
    public Pagina<DatosVenta> consultar(UsuarioActual usuario, Long ventaId,
            LocalDate fecha, Estado estado, int pagina, int tamanio) {
        exigirGerente(usuario);
        if (ventaId != null && ventaId <= 0) {
            throw new DatoInvalidoException("id", "El ID de venta debe ser positivo.");
        }
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        LocalDateTime desde = fecha == null ? LocalDateTime.of(1, 1, 1, 0, 0) : fecha.atStartOfDay();
        LocalDateTime hasta = fecha == null ? LocalDateTime.of(9999, 12, 31, 23, 59, 59, 999_999_999)
                : fecha.plusDays(1).atStartOfDay();
        var resultado = ventas.buscarDeSucursal(usuario.sucursalId(), ventaId, desde, hasta, estado,
                PageRequest.of(paginaSegura, tamanioSeguro,
                        Sort.by(Sort.Order.desc("fechaHora"), Sort.Order.desc("id"))))
                .map(DatosVenta::new);
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(),
                resultado.getTotalPages(), resultado.getNumber(), resultado.getSize());
    }

    private void exigirGerente(UsuarioActual usuario) {
        if (usuario.rol() != Rol.GERENTE || usuario.sucursalId() == null) {
            throw new OperacionNoPermitidaException("Únicamente el gerente puede consultar las ventas.");
        }
        usuarios.findById(usuario.id())
                .filter(persona -> persona.isActivo() && persona.getRol() == Rol.GERENTE
                        && persona.getSucursal() != null && persona.getSucursal().getId().equals(usuario.sucursalId()))
                .orElseThrow(() -> new OperacionNoPermitidaException(
                        "Únicamente el gerente puede consultar las ventas."));
    }

    private static String validarMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new DatoInvalidoException("motivo", "Escribe el motivo de la anulación.");
        }
        String normalizado = motivo.strip();
        if (normalizado.length() > 250) {
            throw new DatoInvalidoException("motivo", "El motivo no puede superar 250 caracteres.");
        }
        return normalizado;
    }

    /** Verifica la suma por detalle antes de agrupar por lote para la devolución. */
    private Map<Long, SalidaAcumulada> validarSalidas(Venta venta) {
        List<VentaRepository.SalidaOriginal> filas = ventas.buscarSalidasOriginales(venta.getId());
        Map<Long, Integer> cantidadPorDetalle = new HashMap<>();
        Map<Long, SalidaAcumulada> acumuladas = new HashMap<>();
        Map<Long, Long> productoPorDetalle = new HashMap<>();
        for (var fila : filas) {
            if (fila.getCantidad() == null || fila.getCantidad() <= 0 || fila.getLoteId() == null) {
                throw new DatoInvalidoException("ventaId", "Las salidas originales de la venta no son válidas.");
            }
            productoPorDetalle.put(fila.getDetalleId(), fila.getProductoId());
            try {
                cantidadPorDetalle.merge(fila.getDetalleId(), fila.getCantidad(), Math::addExact);
                SalidaAcumulada anterior = acumuladas.get(fila.getLoteId());
                if (anterior != null && !anterior.productoId().equals(fila.getProductoId())) {
                    throw new DatoInvalidoException("ventaId", "Un lote original aparece asociado a productos distintos.");
                }
                acumuladas.put(fila.getLoteId(), new SalidaAcumulada(fila.getProductoId(),
                        anterior == null ? fila.getCantidad() : Math.addExact(anterior.cantidad(), fila.getCantidad())));
            } catch (ArithmeticException error) {
                throw new DatoInvalidoException("ventaId", "Las cantidades originales superan el máximo permitido.");
            }
        }
        if (filas.isEmpty() || productoPorDetalle.size() != venta.getDetalles().size()) {
            throw new DatoInvalidoException("ventaId", "Las salidas originales de la venta están incompletas.");
        }
        Map<Long, Integer> esperadas = new HashMap<>();
        for (var fila : filas) {
            Integer anterior = esperadas.putIfAbsent(fila.getDetalleId(), fila.getCantidadDetalle());
            if (fila.getCantidadDetalle() == null || fila.getCantidadDetalle() <= 0
                    || (anterior != null && !anterior.equals(fila.getCantidadDetalle()))) {
                throw new DatoInvalidoException("ventaId", "El detalle de la venta no es consistente.");
            }
        }
        for (var detalle : esperadas.entrySet()) {
            if (!detalle.getValue().equals(cantidadPorDetalle.get(detalle.getKey()))) {
                throw new DatoInvalidoException("ventaId", "Las cantidades por lote no coinciden con el detalle vendido.");
            }
        }
        return acumuladas;
    }

    private record SalidaAcumulada(Long productoId, int cantidad) {
    }

    /** Comprueba que la afiliación marcada tenga tarjeta y evita guardar tarjetas sin afiliación. */
    private static void validarDatosAfiliacion(ConfirmacionVenta solicitud) {
        boolean afiliado = Boolean.TRUE.equals(solicitud.clienteAfiliado());
        String tarjeta = solicitud.numeroTarjeta();
        if (afiliado && (tarjeta == null || tarjeta.isBlank())) {
            throw new DatoInvalidoException("numeroTarjeta", "Escribe el número de tarjeta.");
        }
        if (!afiliado && tarjeta != null && !tarjeta.isBlank()) {
            throw new DatoInvalidoException("numeroTarjeta", "Marca la afiliación para usar el número de tarjeta.");
        }
        if (!afiliado && Boolean.TRUE.equals(solicitud.registrarTarjetaNueva())) {
            throw new DatoInvalidoException("registrarTarjetaNueva", "Marca la afiliación para registrar una tarjeta.");
        }
    }

    /** Reutiliza una tarjeta activa y exige confirmación antes de registrar una nueva. */
    private TarjetaAfiliacion buscarOCrearTarjetaAfiliacion(String numeroTarjeta, boolean registrarTarjetaNueva) {
        String numeroNormalizado = numeroTarjeta.strip();
        return tarjetas.findByNumeroTarjeta(numeroNormalizado)
                .map(tarjeta -> {
                    if (!tarjeta.isActiva()) {
                        throw new DatoInvalidoException("numeroTarjeta", "La tarjeta de afiliación está inactiva.");
                    }
                    return tarjeta;
                })
                .orElseGet(() -> {
                    if (!registrarTarjetaNueva) {
                        throw new TarjetaAfiliacionNoRegistradaException();
                    }
                    return tarjetas.save(new TarjetaAfiliacion(numeroNormalizado));
                });
    }

    /** Rechaza los datos ausentes antes de bloquear existencias o registrar la venta. */
    private static void validarDatosReceta(ConfirmacionVenta solicitud) {
        if (solicitud.numeroColegiado() == null || solicitud.numeroColegiado().isBlank()) {
            throw new DatoInvalidoException("numeroColegiado", "Escribe el número de colegiado.");
        }
        if (solicitud.nombrePaciente() == null || solicitud.nombrePaciente().isBlank()) {
            throw new DatoInvalidoException("nombrePaciente", "Escribe el nombre del paciente.");
        }
    }
}
