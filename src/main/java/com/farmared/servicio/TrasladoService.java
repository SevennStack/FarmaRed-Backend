package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.modelo.CambioEstadoTraslado;
import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Producto;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Traslado;
import com.farmared.repositorio.CambioEstadoTrasladoRepository;
import com.farmared.repositorio.LoteRepository;
import com.farmared.repositorio.ProductoRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.TrasladoRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosTraslado;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.RechazoTraslado;
import com.farmared.servicio.dto.SolicitudTraslado;
import com.farmared.servicio.dto.UsuarioActual;

@Service
public class TrasladoService {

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

    /** Decide el gerente del origen, porque la mercadería sale de su inventario (SUP-9). */
    private Traslado buscarEnOrigen(Long id, UsuarioActual usuario) {
        Traslado traslado = traslados.buscarParaCambiarEstado(id)
                .orElseThrow(() -> new NoEncontradoException("El traslado no existe."));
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
