package com.farmared.servicio.dto;

import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;

/** Datos que se muestran de un usuario. Nunca incluye la contraseña, ni cifrada. */
public record DatosUsuario(Long id, String nombreCompleto, String nombreUsuario, Rol rol, boolean activo,
        Long sucursalId, String sucursal) {

    public DatosUsuario(Usuario usuario) {
        this(usuario, usuario.getSucursal());
    }

    private DatosUsuario(Usuario usuario, Sucursal sucursal) {
        this(usuario.getId(), usuario.getNombreCompleto(), usuario.getNombreUsuario(), usuario.getRol(),
                usuario.isActivo(), sucursal == null ? null : sucursal.getId(),
                sucursal == null ? null : sucursal.getNombre());
    }
}
