package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.UsuarioService;
import com.farmared.servicio.dto.DatosUsuario;

@WebMvcTest(UsuarioController.class)
class UsuarioControllerTest extends PruebaDeControlador {

    private static final String CAJERO = """
            {"nombreCompleto": "Juan Pérez", "nombreUsuario": "jperez", "contrasena": "clave-segura",
             "rol": "CAJERO", "sucursalId": 1}""";

    @MockitoBean
    private UsuarioService usuarios;

    @Test
    void administrador_registraUnUsuario() throws Exception {
        // Dado un administrador general con sesión
        conSesion(Rol.ADMINISTRADOR_GENERAL);
        when(usuarios.registrar(any()))
                .thenReturn(new DatosUsuario(5L, "Juan Pérez", "jperez", Rol.CAJERO, true, 1L, "Centro"));

        // Cuando registra un cajero
        mockMvc.perform(post("/usuarios").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(CAJERO))
                // Entonces responde 201 con sus datos y sin la contraseña
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.contrasena").doesNotExist());
    }

    @Test
    void gerente_noPuedeRegistrarUsuarios() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando registra un usuario
        mockMvc.perform(post("/usuarios").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(CAJERO))
                // Entonces responde 403 y no se guarda nada
                .andExpect(status().isForbidden());
        verifyNoInteractions(usuarios);
    }

    @Test
    void rolQueNoExiste_esRechazado() throws Exception {
        // Dado un administrador general con sesión
        conSesion(Rol.ADMINISTRADOR_GENERAL);

        // Cuando registra un usuario con un rol que no existe
        mockMvc.perform(post("/usuarios").header("Authorization", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(CAJERO.replace("CAJERO", "DUENO")))
                // Entonces responde 400 y no se guarda nada
                .andExpect(status().isBadRequest());
        verifyNoInteractions(usuarios);
    }
}
