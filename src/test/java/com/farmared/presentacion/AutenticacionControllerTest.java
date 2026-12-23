package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.farmared.dominio.excepcion.CredencialesInvalidasException;
import com.farmared.dominio.excepcion.UsuarioInactivoException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.AutenticacionService;
import com.farmared.servicio.dto.InicioSesion;
import com.farmared.servicio.dto.SesionIniciada;

@WebMvcTest(AutenticacionController.class)
class AutenticacionControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private AutenticacionService autenticacion;

    @Test
    void iniciarSesion_respondeElToken() throws Exception {
        // Dados un usuario y una contraseña correctos
        when(autenticacion.iniciarSesion(new InicioSesion("jperez", "una-clave")))
                .thenReturn(new SesionIniciada("token", "Juan Pérez", Rol.CAJERO, "Centro"));

        // Cuando inicia sesión
        iniciar("jperez", "una-clave")
                // Entonces responde 200 con el token, el rol y la sucursal
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("token"))
                .andExpect(jsonPath("$.rol").value("CAJERO"))
                .andExpect(jsonPath("$.sucursal").value("Centro"));
    }

    @Test
    void camposVacios_seRechazanSinConsultarElServicio() throws Exception {
        // Dados los dos campos vacíos, cuando inicia sesión
        iniciar("", "")
                // Entonces responde 400 con los dos campos y no llama al servicio
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombreUsuario").exists())
                .andExpect(jsonPath("$.campos.contrasena").exists());
        verifyNoInteractions(autenticacion);
    }

    @Test
    void credencialesInvalidas_responde401() throws Exception {
        // Dada una contraseña incorrecta
        when(autenticacion.iniciarSesion(any())).thenThrow(new CredencialesInvalidasException());

        // Cuando inicia sesión
        iniciar("jperez", "otra")
                // Entonces responde 401 con el mensaje
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("El usuario o la contraseña no son válidos."));
    }

    @Test
    void usuarioInactivo_responde403() throws Exception {
        // Dado un usuario inactivo
        when(autenticacion.iniciarSesion(any())).thenThrow(new UsuarioInactivoException());

        // Cuando inicia sesión
        iniciar("jperez", "una-clave")
                // Entonces responde 403 e indica que está inactivo
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("USUARIO_INACTIVO"));
    }

    private ResultActions iniciar(String usuario, String contrasena)
            throws Exception {
        return mockMvc.perform(post("/autenticacion/inicio").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombreUsuario\": \"%s\", \"contrasena\": \"%s\"}".formatted(usuario, contrasena)));
    }
}
