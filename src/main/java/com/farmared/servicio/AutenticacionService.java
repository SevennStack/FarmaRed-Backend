package com.farmared.servicio;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.farmared.dominio.excepcion.CredencialesInvalidasException;
import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.dominio.excepcion.UsuarioInactivoException;
import com.farmared.dominio.modelo.Sesion;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.SesionRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.InicioSesion;
import com.farmared.servicio.dto.SesionIniciada;
import com.farmared.servicio.dto.UsuarioActual;

@Service
public class AutenticacionService {

    private final UsuarioRepository usuarios;
    private final SesionRepository sesiones;
    private final PasswordEncoder codificador;
    private final TokenService tokens;
    private final Clock reloj;
    private final Duration duracion;
    /** Se compara cuando el usuario no existe, para que la respuesta tarde lo mismo. */
    private final String contrasenaFicticia;

    public AutenticacionService(UsuarioRepository usuarios, SesionRepository sesiones, PasswordEncoder codificador,
            TokenService tokens, Clock reloj, @Value("${farmared.jwt.duracion}") Duration duracion) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.codificador = codificador;
        this.tokens = tokens;
        this.reloj = reloj;
        this.duracion = duracion;
        this.contrasenaFicticia = codificador.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public SesionIniciada iniciarSesion(InicioSesion datos) {
        Usuario usuario = usuarios.findByNombreUsuario(Usuario.normalizar(datos.nombreUsuario())).orElse(null);
        String cifrada = usuario == null ? contrasenaFicticia : usuario.getContrasenaCifrada();
        if (!codificador.matches(datos.contrasena(), cifrada) || usuario == null) {
            throw new CredencialesInvalidasException();
        }
        if (!usuario.isActivo()) {
            throw new UsuarioInactivoException();
        }
        LocalDateTime ahora = LocalDateTime.now(reloj).truncatedTo(ChronoUnit.SECONDS);
        Sesion sesion = sesiones.save(new Sesion(usuario, ahora, ahora.plus(duracion)));
        return new SesionIniciada(tokens.crear(sesion), usuario.getNombreCompleto(), usuario.getRol(),
                usuario.getSucursal() == null ? null : usuario.getSucursal().getNombre());
    }

    /** Comprueba el token de cada solicitud. Los datos salen de la base, por si cambiaron desde que se creó. */
    @Transactional(readOnly = true)
    public UsuarioActual comprobar(String token) {
        LocalDateTime ahora = LocalDateTime.now(reloj);
        return sesiones.findById(tokens.leerSesion(token))
                .filter(sesion -> sesion.estaActiva(ahora) && sesion.getUsuario().isActivo())
                .map(UsuarioActual::new)
                .orElseThrow(SesionInvalidaException::new);
    }

    @Transactional
    public void cerrarSesion(UUID sesionId) {
        sesiones.findById(sesionId).ifPresent(sesion -> sesion.cerrar(LocalDateTime.now(reloj)));
    }
}
