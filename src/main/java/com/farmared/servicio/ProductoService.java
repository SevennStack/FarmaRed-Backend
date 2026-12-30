package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.ExistenciaProducto;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosAlertaProducto;
import com.farmared.servicio.dto.DatosProducto;
import com.farmared.servicio.dto.SolicitudProducto;
import com.farmared.servicio.dto.UsuarioActual;

@Service
public class ProductoService {

    private final ProductoRepository productos;
    private final SucursalRepository sucursales;
    private final PermisoService permisos;
    private final Clock reloj;

    public ProductoService(ProductoRepository productos, SucursalRepository sucursales, PermisoService permisos,
            Clock reloj) {
        this.productos = productos;
        this.sucursales = sucursales;
        this.permisos = permisos;
        this.reloj = reloj;
    }

    /** Busca por código o nombre, y por categoría. Incluye los productos dados de baja. */
    @Transactional(readOnly = true)
    public List<DatosProducto> consultar(String texto, String categoria) {
        return productos.buscar(texto.strip(), categoria.strip()).stream().map(DatosProducto::new).toList();
    }

    @Transactional(readOnly = true)
    public List<String> consultarCategorias() {
        return productos.buscarCategorias();
    }

    /** Productos de la sucursal del usuario con existencia por debajo del mínimo (RN-17). */
    @Transactional(readOnly = true)
    public List<DatosAlertaProducto> consultarAlertas(UsuarioActual usuario) {
        Sucursal sucursal = buscarSucursal(usuario.sucursalId());
        permisos.exigirSucursal(usuario, sucursal);
        return productos.buscarExistencias(sucursal.getId(), LocalDate.now(reloj)).stream()
                .filter(ExistenciaProducto::bajoElMinimo)
                .map(DatosAlertaProducto::new)
                .toList();
    }

    @Transactional
    public DatosProducto registrar(SolicitudProducto datos) {
        Producto producto = new Producto(datos.codigo(), datos.nombre(), datos.presentacion(), datos.precio(),
                datos.categoria(), datos.requiereReceta(), datos.existenciaMinima());
        if (productos.existsByCodigoIgnoreCase(producto.getCodigo())) {
            throw codigoRepetido();
        }
        return new DatosProducto(productos.save(producto));
    }

    @Transactional
    public DatosProducto modificar(Long id, SolicitudProducto datos) {
        Producto producto = buscar(id);
        if (productos.existsByCodigoIgnoreCaseAndIdNot(datos.codigo().strip(), id)) {
            throw codigoRepetido();
        }
        producto.modificar(datos.codigo(), datos.nombre(), datos.presentacion(), datos.precio(), datos.categoria(),
                datos.requiereReceta(), datos.existenciaMinima());
        return new DatosProducto(producto);
    }

    @Transactional
    public DatosProducto darDeBaja(Long id) {
        Producto producto = buscar(id);
        producto.darDeBaja();
        return new DatosProducto(producto);
    }

    private Producto buscar(Long id) {
        return productos.findById(id).orElseThrow(() -> new NoEncontradoException("El producto no existe."));
    }

    private Sucursal buscarSucursal(Long id) {
        if (id == null) {
            throw new DatoInvalidoException("sucursalId", "Tu usuario no tiene una sucursal asignada.");
        }
        return sucursales.findById(id)
                .orElseThrow(() -> new NoEncontradoException("La sucursal no existe."));
    }

    private static DatoDuplicadoException codigoRepetido() {
        return new DatoDuplicadoException("El código de producto ya existe.");
    }
}
