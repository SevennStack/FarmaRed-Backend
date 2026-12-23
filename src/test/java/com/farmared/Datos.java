package com.farmared;

import org.springframework.test.util.ReflectionTestUtils;

import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;

/** Registros de prueba con el id que en la aplicación asigna la base de datos. */
public final class Datos {

    private Datos() {
    }

    public static Sucursal sucursal(long id, String nombre) {
        return conId(new Sucursal(nombre, "Zona 1"), id);
    }

    public static Usuario usuario(long id, String nombreUsuario, Rol rol, Sucursal sucursal) {
        return usuario(id, nombreUsuario, "cifrada", rol, sucursal);
    }

    public static Usuario usuario(long id, String nombreUsuario, String cifrada, Rol rol, Sucursal sucursal) {
        return conId(new Usuario("Nombre de prueba", nombreUsuario, cifrada, rol, sucursal), id);
    }

    public static <T> T conId(T entidad, long id) {
        ReflectionTestUtils.setField(entidad, "id", id);
        return entidad;
    }
}
