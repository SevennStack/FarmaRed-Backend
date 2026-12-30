package com.farmared.presentacion;

import static org.mockito.Mockito.when;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.farmared.configuracion.CorsConfig;
import com.farmared.configuracion.SeguridadConfig;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.AutenticacionService;
import com.farmared.servicio.dto.UsuarioActual;

/** Prueba los controladores con la seguridad real y los servicios simulados. */
@Import({SeguridadConfig.class, CorsConfig.class})
@TestPropertySource(properties = "farmared.cors.origenes=http://localhost:4200")
abstract class PruebaDeControlador {

    static final String TOKEN = "Bearer token";

    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    AutenticacionService autenticacion;

    /** Hace que TOKEN corresponda a un usuario con ese rol. */
    UsuarioActual conSesion(Rol rol) {
        Long sucursal = rol == Rol.ADMINISTRADOR_GENERAL ? null : 1L;
        UsuarioActual usuario = new UsuarioActual(1L, "prueba", rol, sucursal, UUID.randomUUID());
        when(autenticacion.comprobar("token")).thenReturn(usuario);
        return usuario;
    }
}
