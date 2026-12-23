package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.CredencialesInvalidasException;
import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.dominio.excepcion.UsuarioInactivoException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sesion;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.SesionRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.InicioSesion;
import com.farmared.servicio.dto.SesionIniciada;
import com.farmared.servicio.dto.UsuarioActual;

@ExtendWith(MockitoExtension.class)
class AutenticacionServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Guatemala");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 1, 5, 8, 0);
    private static final String CONTRASENA = "clave-correcta";
    /** Costo mínimo de BCrypt, para que las pruebas sean rápidas. */
    private static final PasswordEncoder CODIFICADOR = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private SesionRepository sesiones;
    @Mock
    private TokenService tokens;

    private AutenticacionService servicio;
    private Usuario cajero;

    @BeforeEach
    void preparar() {
        Clock reloj = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
        servicio = new AutenticacionService(usuarios, sesiones, CODIFICADOR, tokens, reloj, Duration.ofHours(8));
        cajero = Datos.usuario(1, "jperez", CODIFICADOR.encode(CONTRASENA), Rol.CAJERO, Datos.sucursal(1, "Centro"));
    }

    // HU-01 C1
    @Test
    void iniciarSesionConDatosCorrectos_devuelveTokenRolYSucursal() {
        // Dado un cajero registrado en la sucursal Centro
        when(usuarios.findByNombreUsuario("jperez")).thenReturn(Optional.of(cajero));
        when(sesiones.save(any())).thenAnswer(llamada -> llamada.getArgument(0));
        when(tokens.crear(any())).thenReturn("token");

        // Cuando inicia sesión con sus datos correctos
        SesionIniciada respuesta = servicio.iniciarSesion(new InicioSesion(" JPerez ", CONTRASENA));

        // Entonces recibe su token, rol y sucursal, y la sesión vence en 8 horas
        assertEquals(new SesionIniciada("token", "Nombre de prueba", Rol.CAJERO, "Centro"), respuesta);
        ArgumentCaptor<Sesion> guardada = ArgumentCaptor.forClass(Sesion.class);
        verify(sesiones).save(guardada.capture());
        assertEquals(AHORA.plusHours(8), guardada.getValue().getFechaVencimiento());
    }

    // HU-01 C2
    @Test
    void iniciarSesionComoAdministrador_noLlevaSucursal() {
        // Dado un administrador general, que no tiene sucursal
        Usuario administrador = Datos.usuario(2, "admin", CODIFICADOR.encode(CONTRASENA),
                Rol.ADMINISTRADOR_GENERAL, null);
        when(usuarios.findByNombreUsuario("admin")).thenReturn(Optional.of(administrador));

        // Cuando inicia sesión
        SesionIniciada respuesta = servicio.iniciarSesion(new InicioSesion("admin", CONTRASENA));

        // Entonces la respuesta lleva su rol y ninguna sucursal
        assertEquals(Rol.ADMINISTRADOR_GENERAL, respuesta.rol());
        assertNull(respuesta.sucursal());
    }

    // HU-01 C3
    @Test
    void contrasenaIncorrectaYUsuarioInexistente_danElMismoMensaje() {
        // Dado un usuario que existe y otro que no
        when(usuarios.findByNombreUsuario("jperez")).thenReturn(Optional.of(cajero));
        when(usuarios.findByNombreUsuario("nadie")).thenReturn(Optional.empty());

        // Cuando el primero falla su contraseña y el segundo intenta entrar
        String contrasenaIncorrecta = assertThrows(CredencialesInvalidasException.class,
                () -> servicio.iniciarSesion(new InicioSesion("jperez", "otra-clave"))).getMessage();
        String usuarioInexistente = assertThrows(CredencialesInvalidasException.class,
                () -> servicio.iniciarSesion(new InicioSesion("nadie", CONTRASENA))).getMessage();

        // Entonces los dos reciben el mismo mensaje y no se crea ninguna sesión
        assertEquals(contrasenaIncorrecta, usuarioInexistente);
        verify(sesiones, never()).save(any());
    }

    // HU-01 C4
    @Test
    void usuarioInactivoConContrasenaCorrecta_esRechazadoPorInactivo() {
        // Dado un usuario inactivo
        cajero.desactivar();
        when(usuarios.findByNombreUsuario("jperez")).thenReturn(Optional.of(cajero));

        // Cuando inicia sesión con su contraseña correcta, entonces se rechaza por inactivo
        assertThrows(UsuarioInactivoException.class,
                () -> servicio.iniciarSesion(new InicioSesion("jperez", CONTRASENA)));
        verify(sesiones, never()).save(any());
    }

    @Test
    void usuarioInactivoConContrasenaIncorrecta_noRevelaQueExiste() {
        // Dado un usuario inactivo
        cajero.desactivar();
        when(usuarios.findByNombreUsuario("jperez")).thenReturn(Optional.of(cajero));

        // Cuando falla su contraseña, entonces recibe el mismo error que si no existiera
        assertThrows(CredencialesInvalidasException.class,
                () -> servicio.iniciarSesion(new InicioSesion("jperez", "otra-clave")));
    }

    @Test
    void sesionAbierta_devuelveLosDatosActualesDelUsuario() {
        // Dada una sesión abierta
        Sesion sesion = sesionDe(cajero);

        // Cuando se comprueba su token
        UsuarioActual actual = servicio.comprobar("token");

        // Entonces devuelve los datos del usuario y de su sesión
        assertEquals(new UsuarioActual(1L, "jperez", Rol.CAJERO, 1L, sesion.getId()), actual);
    }

    // HU-02 C1 y C2
    @Test
    void despuesDeCerrarSesion_elMismoTokenEsRechazado() {
        // Dada una sesión abierta
        Sesion sesion = sesionDe(cajero);

        // Cuando se cierra
        servicio.cerrarSesion(sesion.getId());

        // Entonces su token ya no sirve
        assertThrows(SesionInvalidaException.class, () -> servicio.comprobar("token"));
    }

    @Test
    void usuarioDesactivado_noPuedeSeguirUsandoSuToken() {
        // Dado un usuario desactivado que todavía tiene una sesión abierta
        sesionDe(cajero);
        cajero.desactivar();

        // Cuando usa su token, entonces se rechaza
        assertThrows(SesionInvalidaException.class, () -> servicio.comprobar("token"));
    }

    @Test
    void sesionQueNoExiste_esRechazada() {
        // Dado un token cuya sesión no existe
        UUID id = UUID.randomUUID();
        when(tokens.leerSesion("token")).thenReturn(id);
        when(sesiones.findById(id)).thenReturn(Optional.empty());

        // Cuando se comprueba, entonces se rechaza
        assertThrows(SesionInvalidaException.class, () -> servicio.comprobar("token"));
    }

    private Sesion sesionDe(Usuario usuario) {
        Sesion sesion = new Sesion(usuario, AHORA, AHORA.plusHours(8));
        when(tokens.leerSesion("token")).thenReturn(sesion.getId());
        when(sesiones.findById(sesion.getId())).thenReturn(Optional.of(sesion));
        return sesion;
    }
}
