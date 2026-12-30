package com.farmared.servicio.dto;

import java.util.UUID;

import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sesion;
import com.farmared.dominio.modelo.Usuario;

/**
 * Usuario que hace la solicitud.
 *
 * @param sucursalId vacío para el administrador general
 */
public record UsuarioActual(Long id, String nombreUsuario, Rol rol, Long sucursalId, UUID sesionId) {

    public UsuarioActual(Sesion sesion) {
        this(sesion.getUsuario(), sesion.getId());
    }

    private UsuarioActual(Usuario usuario, UUID sesionId) {
        this(usuario.getId(), usuario.getNombreUsuario(), usuario.getRol(),
                usuario.getSucursal() == null ? null : usuario.getSucursal().getId(), sesionId);
    }
}
