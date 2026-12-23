package com.farmared.servicio;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.Producto;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.servicio.dto.DatosProducto;
import com.farmared.servicio.dto.SolicitudProducto;

@Service
public class ProductoService {

    private final ProductoRepository productos;

    public ProductoService(ProductoRepository productos) {
        this.productos = productos;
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

    private static DatoDuplicadoException codigoRepetido() {
        return new DatoDuplicadoException("El código de producto ya existe.");
    }
}
