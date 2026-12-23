package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sucursal;
import com.farmared.dominio.modelo.Usuario;

class PermisoServiceTest {

    private final PermisoService permisos = new PermisoService();
    private final Sucursal centro = Datos.sucursal(1, "Centro");
    private final Sucursal norte = Datos.sucursal(2, "Norte");
    private final Usuario gerente = Datos.usuario(1, "gerente", Rol.GERENTE, centro);

    @Test
    void operarEnSuSucursal_esPermitido() {
        // Dado un gerente del Centro, cuando opera en el Centro, entonces se le permite
        assertDoesNotThrow(() -> permisos.exigirSucursal(gerente, centro));
    }

    // HU-03 C3
    @Test
    void operarEnOtraSucursal_esRechazado() {
        // Dado un gerente del Centro, cuando opera en la sucursal Norte
        OperacionNoPermitidaException error = assertThrows(OperacionNoPermitidaException.class,
                () -> permisos.exigirSucursal(gerente, norte));

        // Entonces se rechaza y el mensaje indica la sucursal
        assertEquals("No perteneces a la sucursal Norte.", error.getMessage());
    }
}
