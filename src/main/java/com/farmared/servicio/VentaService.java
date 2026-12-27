package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.LotesVencidosException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.TurnoCerradoException;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Receta;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.dominio.modelo.Venta;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.RecetaRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.repositorio.VentaRepository;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.UsuarioActual;
import com.farmared.servicio.dto.VentaRegistrada;

@Service
public class VentaService {

    private final LoteRepository lotes;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;
    private final VentaRepository ventas;
    private final RecetaRepository recetas;
    private final Clock reloj;

    public VentaService(LoteRepository lotes, ProductoRepository productos, UsuarioRepository usuarios,
            VentaRepository ventas, RecetaRepository recetas, Clock reloj) {
        this.lotes = lotes;
        this.productos = productos;
        this.usuarios = usuarios;
        this.ventas = ventas;
        this.recetas = recetas;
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
        if (Boolean.TRUE.equals(solicitud.clienteAfiliado())) {
            venta.aplicarDescuentoAfiliacion(solicitud.numeroTarjeta());
        }
        Venta registrada = ventas.save(venta);
        if (requiereReceta) {
            recetas.save(new Receta(registrada, solicitud.numeroColegiado(), solicitud.nombrePaciente()));
        }
        return new VentaRegistrada(registrada.getId(), registrada.getFechaHora(), registrada.getSubtotal(),
                registrada.getDescuento(), registrada.getTotal());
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
