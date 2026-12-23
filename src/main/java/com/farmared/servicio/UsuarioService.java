package com.farmared.servicio;

import java.nio.charset.StandardCharsets;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.UsuarioRepository;

@Service
public class UsuarioService {

    private static final int CONTRASENA_MINIMA = 8;
    /** BCrypt no admite más. Una letra con tilde ocupa dos. */
    private static final int CONTRASENA_MAXIMA_BYTES = 72;

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.codificador = codificador;
    }

    /** Crea al administrador por defecto solo si no hay ninguno (RN-12). */
    @Transactional
    public void crearAdministradorInicial(String nombreUsuario, String contrasena) {
        if (usuarios.existsByRol(Rol.ADMINISTRADOR_GENERAL)) {
            return;
        }
        if (nombreUsuario.isBlank()) {
            throw new DatoInvalidoException("nombreUsuario", "Falta el usuario del administrador inicial.");
        }
        usuarios.save(new Usuario("Administrador general", nombreUsuario, cifrar(contrasena),
                Rol.ADMINISTRADOR_GENERAL, null));
    }

    private String cifrar(String contrasena) {
        if (contrasena.length() < CONTRASENA_MINIMA) {
            throw new DatoInvalidoException("contrasena", "La contraseña debe tener al menos 8 caracteres.");
        }
        if (contrasena.getBytes(StandardCharsets.UTF_8).length > CONTRASENA_MAXIMA_BYTES) {
            throw new DatoInvalidoException("contrasena", "La contraseña es demasiado larga.");
        }
        return codificador.encode(contrasena);
    }
}
