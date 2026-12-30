package com.farmared.servicio;

import org.springframework.stereotype.Service;

import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.servicio.dto.UsuarioActual;

/** Permisos que dependen de los datos. Los permisos por rol se indican en cada controlador. */
@Service
public class PermisoService {

    /** Cada usuario solo registra operaciones en su sucursal (RN-13, SUP-1). */
    public void exigirSucursal(Usuario usuario, Sucursal sucursal) {
        if (!usuario.perteneceA(sucursal)) {
            throw new OperacionNoPermitidaException("No perteneces a la sucursal " + sucursal.getNombre() + ".");
        }
    }

    /** La sucursal de una operación autenticada nunca se toma del formulario. */
    public void exigirSucursal(UsuarioActual usuario, Sucursal sucursal) {
        if (usuario.sucursalId() == null || !usuario.sucursalId().equals(sucursal.getId())) {
            throw new OperacionNoPermitidaException("No perteneces a la sucursal " + sucursal.getNombre() + ".");
        }
    }
}
