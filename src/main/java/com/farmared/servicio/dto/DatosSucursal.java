package com.farmared.servicio.dto;

import com.farmared.dominio.modelo.Sucursal;

public record DatosSucursal(Long id, String nombre, String direccion) {

    public DatosSucursal(Sucursal sucursal) {
        this(sucursal.getId(), sucursal.getNombre(), sucursal.getDireccion());
    }
}
