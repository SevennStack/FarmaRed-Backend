package com.farmared.servicio.dto;

import com.farmared.dominio.modelo.Proveedor;

public record DatosProveedor(Long id, String nombre, String nit, String telefono) {

    public DatosProveedor(Proveedor proveedor) {
        this(proveedor.getId(), proveedor.getNombre(), proveedor.getNit(), proveedor.getTelefono());
    }
}
