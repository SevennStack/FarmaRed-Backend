package com.farmared.dominio.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.farmared.Datos;

class UsuarioTest {

    private final Sucursal centro = Datos.sucursal(1, "Centro");
    private final Sucursal norte = Datos.sucursal(2, "Norte");
    private final Usuario cajero = Datos.usuario(10, "JPerez ", Rol.CAJERO, centro);

    @Test
    void usuarioNuevo_quedaActivoYConSuNombreNormalizado() {
        // Dado un nombre con mayúsculas y espacios, cuando se crea el usuario, entonces queda activo y normalizado
        assertTrue(cajero.isActivo());
        assertEquals("jperez", cajero.getNombreUsuario());
    }

    @Test
    void usuarioNuevo_conservaSusDatos() {
        // Dados los datos de un cajero, cuando se crea el usuario
        Usuario usuario = new Usuario("Juan Pérez", "jperez", "cifrada", Rol.CAJERO, centro);

        // Entonces los conserva
        assertEquals("Juan Pérez", usuario.getNombreCompleto());
        assertEquals("cifrada", usuario.getContrasenaCifrada());
        assertEquals(Rol.CAJERO, usuario.getRol());
        assertSame(centro, usuario.getSucursal());
    }

    @Test
    void desactivar_dejaAlUsuarioInactivo() {
        // Dado un usuario activo, cuando se desactiva
        cajero.desactivar();

        // Entonces queda inactivo
        assertFalse(cajero.isActivo());
    }

    @Test
    void perteneceA_reconoceSoloSuSucursal() {
        // Dado un cajero del Centro, cuando se compara con cada sucursal, entonces solo pertenece a la suya
        assertTrue(cajero.perteneceA(Datos.sucursal(1, "Centro")));
        assertFalse(cajero.perteneceA(norte));
    }

    @Test
    void administrador_noPerteneceANingunaSucursal() {
        // Dado un administrador general, que no tiene sucursal
        Usuario administrador = Datos.usuario(1, "admin", Rol.ADMINISTRADOR_GENERAL, null);

        // Cuando se compara con una sucursal, entonces no pertenece a ella
        assertFalse(administrador.perteneceA(centro));
    }
}
