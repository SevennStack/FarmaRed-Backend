package com.farmared.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.repositorio.LoteRepository;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.UsuarioActual;

@Service
public class VentaService {

    private final LoteRepository lotes;
    private final Clock reloj;

    public VentaService(LoteRepository lotes, Clock reloj) {
        this.lotes = lotes;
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
}
