package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.UltimoAdministradorException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sesion;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.SesionRepository;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosUsuario;
import com.farmared.servicio.dto.ModificacionUsuario;
import com.farmared.servicio.dto.RegistroUsuario;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Guatemala");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 1, 5, 8, 0);
    private static final PasswordEncoder CODIFICADOR = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private SucursalRepository sucursales;
    @Mock
    private SesionRepository sesiones;

    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(usuarios, sucursales, sesiones, CODIFICADOR,
                Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA));
    }

    // HU-01 C2
    @Test
    void sinAdministrador_creaElInicialConLaContrasenaCifrada() {
        // Dado un sistema sin administrador, cuando se crea el inicial
        servicio.crearAdministradorInicial("admin", "una-clave-larga");

        // Entonces se guarda sin sucursal y con la contraseña cifrada
        Usuario guardado = usuarioGuardado();
        assertEquals(Rol.ADMINISTRADOR_GENERAL, guardado.getRol());
        assertNull(guardado.getSucursal());
        assertTrue(CODIFICADOR.matches("una-clave-larga", guardado.getContrasenaCifrada()));
    }

    @Test
    void conAdministrador_noCreaOtro() {
        // Dado un sistema que ya tiene administrador
        when(usuarios.existsByRol(Rol.ADMINISTRADOR_GENERAL)).thenReturn(true);

        // Cuando se intenta crear el inicial
        servicio.crearAdministradorInicial("admin", "una-clave-larga");

        // Entonces no se guarda otro
        verify(usuarios, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"'', una-clave-larga", "admin, ''", "admin, corta12"})
    void administradorInicialSinDatosValidos_esRechazado(String nombreUsuario, String contrasena) {
        // Dado un dato vacío o una contraseña corta, cuando se crea el administrador, entonces se rechaza
        assertThrows(DatoInvalidoException.class,
                () -> servicio.crearAdministradorInicial(nombreUsuario, contrasena));
        verify(usuarios, never()).save(any());
    }

    @Test
    void contrasenaMasLargaDeLoQueAdmiteBCrypt_esRechazada() {
        // Dada una contraseña de más de 72 bytes, cuando se crea el administrador, entonces se rechaza
        assertThrows(DatoInvalidoException.class,
                () -> servicio.crearAdministradorInicial("admin", "ñ".repeat(37)));
    }

    // HU-04 C1
    @Test
    void registrarCajero_loGuardaActivoConSuRolYSucursal() {
        // Dada una sucursal que existe
        when(sucursales.findById(1L)).thenReturn(Optional.of(Datos.sucursal(1, "Centro")));
        when(usuarios.save(any())).thenAnswer(llamada -> llamada.getArgument(0));

        // Cuando se registra un cajero en ella
        DatosUsuario respuesta = servicio.registrar(registro("JPerez", "clave-segura", Rol.CAJERO, 1L));

        // Entonces queda activo, con su rol y sucursal, y con la contraseña cifrada
        assertEquals(new DatosUsuario(null, "Juan Pérez", "jperez", Rol.CAJERO, true, 1L, "Centro"), respuesta);
        String cifrada = usuarioGuardado().getContrasenaCifrada();
        assertTrue(CODIFICADOR.matches("clave-segura", cifrada));
    }

    // HU-04 C2
    @Test
    void registrarUsuarioRepetido_esRechazado() {
        // Dado un nombre de usuario que ya existe
        when(usuarios.existsByNombreUsuario("jperez")).thenReturn(true);

        // Cuando se registra otra vez, entonces se rechaza y no se guarda
        assertThrows(DatoDuplicadoException.class,
                () -> servicio.registrar(registro("JPerez", "clave-segura", Rol.CAJERO, 1L)));
        verify(usuarios, never()).save(any());
    }

    // HU-04 C3
    @ParameterizedTest
    @EnumSource(value = Rol.class, mode = EnumSource.Mode.EXCLUDE, names = "ADMINISTRADOR_GENERAL")
    void registrarSinSucursal_esRechazadoEnLosRolesQueLaExigen(Rol rol) {
        // Dado un rol que exige sucursal, cuando se registra sin ella
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(registro("jperez", "clave-segura", rol, null)));

        // Entonces se rechaza, indica el campo y no se guarda
        assertEquals("sucursalId", error.getCampo());
        verify(usuarios, never()).save(any());
    }

    @Test
    void registrarAdministradorConSucursal_esRechazado() {
        // Dada una sucursal que existe
        when(sucursales.findById(1L)).thenReturn(Optional.of(Datos.sucursal(1, "Centro")));

        // Cuando se registra un administrador general en ella, entonces se rechaza
        assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(registro("admin2", "clave-segura", Rol.ADMINISTRADOR_GENERAL, 1L)));
    }

    @Test
    void registrarConSucursalInexistente_esRechazado() {
        // Dada una sucursal que no existe
        when(sucursales.findById(99L)).thenReturn(Optional.empty());

        // Cuando se registra un cajero en ella, entonces se rechaza
        assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(registro("jperez", "clave-segura", Rol.CAJERO, 99L)));
    }

    @Test
    void registrarConContrasenaDeSieteCaracteres_esRechazado() {
        // Dada una contraseña de siete caracteres, cuando se registra el usuario
        DatoInvalidoException error = assertThrows(DatoInvalidoException.class,
                () -> servicio.registrar(registro("jperez", "1234567", Rol.CAJERO, 1L)));

        // Entonces se rechaza e indica el campo
        assertEquals("contrasena", error.getCampo());
    }

    // HU-05 C1
    @Test
    void cambiarDeSucursal_guardaElCambioYCierraSusSesiones() {
        // Dado un cajero del Centro con una sesión abierta
        Usuario cajero = existente(cajeroDelCentro());
        Sesion abierta = sesionDe(cajero);
        when(sucursales.findById(2L)).thenReturn(Optional.of(Datos.sucursal(2, "Norte")));

        // Cuando se le cambia a la sucursal Norte
        DatosUsuario respuesta = servicio.modificar(7L, cambio("jperez", null, Rol.CAJERO, 2L));

        // Entonces se guarda el cambio y se cierra su sesión
        assertEquals("Norte", respuesta.sucursal());
        assertFalse(abierta.estaActiva(AHORA));
    }

    @Test
    void cambiarSoloElNombre_conservaContrasenaYSesiones() {
        // Dado un cajero registrado
        Usuario cajero = existente(cajeroDelCentro());
        when(sucursales.findById(1L)).thenReturn(Optional.of(cajero.getSucursal()));

        // Cuando solo se le cambia el nombre
        DatosUsuario respuesta = servicio.modificar(7L, cambio("jperez", "", Rol.CAJERO, 1L));

        // Entonces conserva su contraseña y no se tocan sus sesiones
        assertEquals("Juan Pérez López", respuesta.nombreCompleto());
        assertEquals("cifrada", cajero.getContrasenaCifrada());
        verifyNoInteractions(sesiones);
    }

    @Test
    void cambiarLaContrasena_laCifraYCierraSusSesiones() {
        // Dado un cajero con una sesión abierta
        Usuario cajero = existente(cajeroDelCentro());
        Sesion abierta = sesionDe(cajero);
        when(sucursales.findById(1L)).thenReturn(Optional.of(cajero.getSucursal()));

        // Cuando se le cambia la contraseña
        servicio.modificar(7L, cambio("jperez", "clave-nueva", Rol.CAJERO, 1L));

        // Entonces se guarda cifrada y se cierra su sesión
        assertTrue(CODIFICADOR.matches("clave-nueva", cajero.getContrasenaCifrada()));
        assertFalse(abierta.estaActiva(AHORA));
    }

    @Test
    void modificarConUnUsuarioQueYaExiste_conservaLosDatosAnteriores() {
        // Dado un cajero y otro usuario que ya usa el nombre nuevo
        Usuario cajero = existente(cajeroDelCentro());
        when(usuarios.existsByNombreUsuarioAndIdNot("otro", 7L)).thenReturn(true);

        // Cuando se le cambia a ese nombre, entonces se rechaza y conserva el suyo
        assertThrows(DatoDuplicadoException.class,
                () -> servicio.modificar(7L, cambio("otro", null, Rol.CAJERO, 1L)));
        assertEquals("jperez", cajero.getNombreUsuario());
    }

    // HU-05 C2
    @Test
    void desactivar_loDejaInactivoSinBorrarloYCierraSusSesiones() {
        // Dado un cajero con una sesión abierta
        Usuario cajero = existente(cajeroDelCentro());
        Sesion abierta = sesionDe(cajero);

        // Cuando se desactiva
        DatosUsuario respuesta = servicio.desactivar(7L);

        // Entonces queda inactivo, se cierra su sesión y no se borra
        assertFalse(respuesta.activo());
        assertFalse(abierta.estaActiva(AHORA));
        verify(usuarios, never()).delete(any());
    }

    // HU-05 C3
    @Test
    void desactivarAlUltimoAdministrador_esRechazado() {
        // Dado el único administrador activo
        Usuario administrador = existente(administrador(7));
        when(usuarios.findByRolAndActivoTrue(Rol.ADMINISTRADOR_GENERAL)).thenReturn(List.of(administrador));

        // Cuando se desactiva, entonces se rechaza y sigue activo
        assertThrows(UltimoAdministradorException.class, () -> servicio.desactivar(7L));
        assertTrue(administrador.isActivo());
    }

    @Test
    void quitarleElRolAlUltimoAdministrador_esRechazado() {
        // Dado el único administrador activo
        Usuario administrador = existente(administrador(7));
        when(usuarios.findByRolAndActivoTrue(Rol.ADMINISTRADOR_GENERAL)).thenReturn(List.of(administrador));

        // Cuando se le cambia el rol, entonces se rechaza y conserva el suyo
        assertThrows(UltimoAdministradorException.class,
                () -> servicio.modificar(7L, cambio("admin", null, Rol.GERENTE, 1L)));
        assertEquals(Rol.ADMINISTRADOR_GENERAL, administrador.getRol());
    }

    @Test
    void desactivarAUnAdministradorCuandoHayOtro_esPermitido() {
        // Dados dos administradores activos
        Usuario administrador = existente(administrador(7));
        when(usuarios.findByRolAndActivoTrue(Rol.ADMINISTRADOR_GENERAL))
                .thenReturn(List.of(administrador, administrador(8)));

        // Cuando se desactiva uno, entonces queda inactivo
        assertFalse(servicio.desactivar(7L).activo());
    }

    @Test
    void desactivarUnUsuarioQueNoExiste_esRechazado() {
        // Dado un usuario que no existe
        when(usuarios.findById(99L)).thenReturn(Optional.empty());

        // Cuando se desactiva, entonces se rechaza
        assertThrows(NoEncontradoException.class, () -> servicio.desactivar(99L));
    }

    @Test
    void consultar_devuelveTambienLosInactivos() {
        // Dado un usuario inactivo
        Usuario inactivo = cajeroDelCentro();
        inactivo.desactivar();
        when(usuarios.findAllByOrderByNombreCompleto()).thenReturn(List.of(inactivo));

        // Cuando se consulta la lista, entonces también aparece
        assertFalse(servicio.consultar().get(0).activo());
    }

    private static Usuario cajeroDelCentro() {
        return Datos.usuario(7, "jperez", Rol.CAJERO, Datos.sucursal(1, "Centro"));
    }

    private static Usuario administrador(long id) {
        return Datos.usuario(id, "admin", Rol.ADMINISTRADOR_GENERAL, null);
    }

    private Usuario existente(Usuario usuario) {
        when(usuarios.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        return usuario;
    }

    private Sesion sesionDe(Usuario usuario) {
        Sesion sesion = new Sesion(usuario, AHORA.minusHours(1), AHORA.plusHours(7));
        when(sesiones.findByUsuarioIdAndFechaCierreIsNull(usuario.getId())).thenReturn(List.of(sesion));
        return sesion;
    }

    private static ModificacionUsuario cambio(String usuario, String contrasena, Rol rol, Long sucursalId) {
        return new ModificacionUsuario("Juan Pérez López", usuario, contrasena, rol, sucursalId);
    }

    private static RegistroUsuario registro(String usuario, String contrasena, Rol rol, Long sucursalId) {
        return new RegistroUsuario("Juan Pérez", usuario, contrasena, rol, sucursalId);
    }

    private Usuario usuarioGuardado() {
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        return guardado.getValue();
    }
}
