package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.Lote;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Proveedor;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.ProveedorRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosAlertaLote;
import com.farmared.servicio.dto.DatosExistencia;
import com.farmared.servicio.dto.DatosLote;
import com.farmared.servicio.dto.DatosReporteLote;
import com.farmared.servicio.dto.RegistroLote;
import com.farmared.servicio.dto.UsuarioActual;
import com.farmared.servicio.dto.Pagina;

@Service
public class LoteService {

    private final LoteRepository lotes;
    private final ProductoRepository productos;
    private final ProveedorRepository proveedores;
    private final SucursalRepository sucursales;
    private final PermisoService permisos;
    private final Clock reloj;

    public LoteService(LoteRepository lotes, ProductoRepository productos, ProveedorRepository proveedores,
            SucursalRepository sucursales, PermisoService permisos, Clock reloj) {
        this.lotes = lotes;
        this.productos = productos;
        this.proveedores = proveedores;
        this.sucursales = sucursales;
        this.permisos = permisos;
        this.reloj = reloj;
    }

    @Transactional
    public DatosLote registrar(RegistroLote datos, UsuarioActual usuario) {
        Sucursal sucursal = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, sucursal);
        Producto producto = buscarProducto(datos.productoId());
        producto.exigirActivo();
        Proveedor proveedor = buscarProveedor(datos.proveedorId());
        LocalDate hoy = LocalDate.now(reloj);
        if (datos.fechaVencimiento().isBefore(hoy)) {
            throw new DatoInvalidoException("fechaVencimiento", "El lote está vencido.");
        }
        if (lotes.existsByProductoIdAndSucursalIdAndNumeroIgnoreCase(producto.getId(), sucursal.getId(),
                datos.numero().strip())) {
            throw new DatoDuplicadoException("El lote ya existe para este producto en tu sucursal.");
        }
        Lote lote = new Lote(datos.numero(), datos.cantidad(), datos.costo(), datos.fechaVencimiento(), producto,
                sucursal, proveedor);
        Lote guardado = lotes.save(lote);
        int existencia = lotes.sumarCantidad(producto.getId(), sucursal.getId()).intValue();
        return new DatosLote(guardado, existencia);
    }

    @Transactional(readOnly = true)
    public Pagina<DatosLote> consultar(UsuarioActual usuario, String texto, Long proveedorId, int pagina,
            int tamanio) {
        Sucursal sucursal = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, sucursal);
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        String textoSeguro = texto == null ? "" : texto.strip();
        var resultado = lotes.buscar(sucursal.getId(), textoSeguro, proveedorId,
                PageRequest.of(paginaSegura, tamanioSeguro, Sort.by("fechaVencimiento").ascending()
                        .and(Sort.by("numero").ascending())))
                .map(lote -> new DatosLote(lote,
                        lotes.sumarCantidad(lote.getProducto().getId(), sucursal.getId()).intValue()));
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    /** Lotes de la sucursal del usuario que ya vencieron o vencen en los próximos 30 días (RN-16). */
    @Transactional(readOnly = true)
    public List<DatosAlertaLote> consultarAlertas(UsuarioActual usuario) {
        Sucursal sucursal = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, sucursal);
        LocalDate hoy = LocalDate.now(reloj);
        return lotes.buscarAlertas(sucursal.getId(), hoy.plusDays(Lote.DIAS_DE_ALERTA)).stream()
                .map(lote -> new DatosAlertaLote(lote, hoy))
                .toList();
    }

    /** Consulta las existencias por producto o sucursal, incluyendo combinaciones sin lotes. */
    @Transactional(readOnly = true)
    public List<DatosExistencia> consultarExistencias(Long productoId, Long sucursalId) {
        if (productoId == null && sucursalId == null) {
            throw new DatoInvalidoException("productoId", "Elige un producto o una sucursal.");
        }

        Producto productoFiltrado = productoId == null ? null : buscarProducto(productoId);
        Sucursal sucursalFiltrada = sucursalId == null ? null : buscarSucursal(sucursalId);
        List<Producto> productosConsultados = productoFiltrado == null
                ? productos.findAll(Sort.by("nombre", "id"))
                : List.of(productoFiltrado);
        List<Sucursal> sucursalesConsultadas = sucursalFiltrada == null
                ? sucursales.findAll(Sort.by("nombre", "id"))
                : List.of(sucursalFiltrada);

        LocalDate hoy = LocalDate.now(reloj);
        record Clave(Long productoId, Long sucursalId) {}
        var lotesPorCombinacion = lotes.buscarExistencias(productoId, sucursalId).stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        lote -> new Clave(lote.getProducto().getId(), lote.getSucursal().getId())));

        return productosConsultados.stream()
                .flatMap(producto -> sucursalesConsultadas.stream()
                        .map(sucursal -> DatosExistencia.de(producto, sucursal,
                                lotesPorCombinacion.getOrDefault(new Clave(producto.getId(), sucursal.getId()),
                                        List.of()),
                                hoy)))
                .toList();
    }

    /**
     * Lotes con existencia de una o de todas las sucursales, primero el que vence antes. Sin fechas, los que vencen en
     * los próximos 30 días (RN-16).
     */
    @Transactional(readOnly = true)
    public Pagina<DatosReporteLote> consultarPorVencer(Long sucursalId, LocalDate desde, LocalDate hasta, int pagina,
            int tamanio) {
        if ((desde == null) != (hasta == null)) {
            throw new DatoInvalidoException(desde == null ? "fechaDesde" : "fechaHasta",
                    "Selecciona la fecha inicial y la fecha final.");
        }
        if (desde != null && desde.isAfter(hasta)) {
            throw new DatoInvalidoException("fechaDesde", "La fecha inicial no puede ser posterior a la fecha final.");
        }
        if (sucursalId != null) {
            buscarSucursal(sucursalId);
        }
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate inicio = desde == null ? hoy : desde;
        LocalDate fin = hasta == null ? hoy.plusDays(Lote.DIAS_DE_ALERTA) : hasta;
        int paginaSegura = Math.max(pagina, 0);
        int tamanioSeguro = Math.min(Math.max(tamanio, 1), 50);
        var resultado = lotes.buscarPorVencer(sucursalId, inicio, fin, PageRequest.of(paginaSegura, tamanioSeguro))
                .map(lote -> new DatosReporteLote(lote, hoy));
        return new Pagina<>(resultado.getContent(), resultado.getTotalElements(), resultado.getTotalPages(),
                resultado.getNumber(), resultado.getSize());
    }

    private Sucursal buscarSucursal(Long id) {
        if (id == null) {
            throw new DatoInvalidoException("sucursalId", "Tu usuario no tiene una sucursal asignada.");
        }
        return sucursales.findById(id)
                .orElseThrow(() -> new NoEncontradoException("La sucursal no existe."));
    }

    private Producto buscarProducto(Long id) {
        return productos.findById(id)
                .orElseThrow(() -> new DatoInvalidoException("productoId", "El producto elegido no existe."));
    }

    private Proveedor buscarProveedor(Long id) {
        return proveedores.findById(id)
                .orElseThrow(() -> new DatoInvalidoException("proveedorId", "El proveedor elegido no existe."));
    }
}
