package com.farmared.servicio;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.servicio.dto.DatosSucursal;
import com.farmared.servicio.dto.RegistroSucursal;

@Service
public class SucursalService {

    private final SucursalRepository sucursales;

    public SucursalService(SucursalRepository sucursales) {
        this.sucursales = sucursales;
    }

    @Transactional(readOnly = true)
    public List<DatosSucursal> consultar() {
        return sucursales.findAllByOrderByNombre().stream().map(DatosSucursal::new).toList();
    }

    /** Una sucursal nueva empieza sin lotes, es decir, con el inventario vacío (RN-15). */
    @Transactional
    public DatosSucursal registrar(RegistroSucursal datos) {
        Sucursal sucursal = new Sucursal(datos.nombre(), datos.direccion());
        if (sucursales.existsByNombreIgnoreCase(sucursal.getNombre())) {
            throw new DatoDuplicadoException("El nombre de la sucursal ya existe.");
        }
        return new DatosSucursal(sucursales.save(sucursal));
    }
}
