package com.farmared.configuracion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.servicio.UsuarioService;

/** Al arrancar, se asegura de que exista un administrador general. */
@Component
public class AdministradorInicial implements ApplicationRunner {

    private final UsuarioService usuarios;
    private final String nombreUsuario;
    private final String contrasena;

    public AdministradorInicial(UsuarioService usuarios,
            @Value("${farmared.admin.usuario}") String nombreUsuario,
            @Value("${farmared.admin.contrasena}") String contrasena) {
        this.usuarios = usuarios;
        this.nombreUsuario = nombreUsuario;
        this.contrasena = contrasena;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        try {
            usuarios.crearAdministradorInicial(nombreUsuario, contrasena);
        } catch (DatoInvalidoException error) {
            throw new IllegalStateException(error.getMessage()
                    + " Revisa FARMARED_ADMIN_USUARIO y FARMARED_ADMIN_CONTRASENA.", error);
        }
    }
}
