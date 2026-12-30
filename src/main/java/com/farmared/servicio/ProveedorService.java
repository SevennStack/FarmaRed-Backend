package com.farmared.servicio;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.modelo.Proveedor;
import com.farmared.repositorio.ProveedorRepository;
import com.farmared.servicio.dto.DatosProveedor;
import com.farmared.servicio.dto.RegistroProveedor;

@Service
public class ProveedorService {

    private final ProveedorRepository proveedores;

    public ProveedorService(ProveedorRepository proveedores) {
        this.proveedores = proveedores;
    }

    @Transactional(readOnly = true)
    public List<DatosProveedor> consultar() {
        return proveedores.findAllByOrderByNombre().stream().map(DatosProveedor::new).toList();
    }

    @Transactional
    public DatosProveedor registrar(RegistroProveedor datos) {
        Proveedor proveedor = new Proveedor(datos.nombre(), datos.nit(), datos.telefono());
        if (proveedores.existsByNitIgnoreCase(proveedor.getNit())) {
            throw new DatoDuplicadoException("El NIT ya existe.");
        }
        return new DatosProveedor(proveedores.save(proveedor));
    }
}
