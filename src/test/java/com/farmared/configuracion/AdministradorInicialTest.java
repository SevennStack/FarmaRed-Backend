package com.farmared.configuracion;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.servicio.UsuarioService;

class AdministradorInicialTest {

    @Test
    void sinDatosDelAdministrador_impideArrancarEIndicaLasVariables() {
        // Dado un arranque sin los datos del administrador
        UsuarioService usuarios = mock(UsuarioService.class);
        doThrow(new DatoInvalidoException("nombreUsuario", "Falta el usuario."))
                .when(usuarios).crearAdministradorInicial("", "");

        // Cuando arranca la API
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new AdministradorInicial(usuarios, "", "").run(null));

        // Entonces se detiene e indica la variable que falta
        assertTrue(error.getMessage().contains("FARMARED_ADMIN_USUARIO"));
    }
}
