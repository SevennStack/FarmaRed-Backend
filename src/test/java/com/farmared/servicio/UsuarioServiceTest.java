package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.SucursalRepository;
import com.farmared.repositorio.UsuarioRepository;
import com.farmared.servicio.dto.DatosUsuario;
import com.farmared.servicio.dto.RegistroUsuario;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final PasswordEncoder CODIFICADOR = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarios;
    @Mock
    private SucursalRepository sucursales;

    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(usuarios, sucursales, CODIFICADOR);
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

    private static RegistroUsuario registro(String usuario, String contrasena, Rol rol, Long sucursalId) {
        return new RegistroUsuario("Juan Pérez", usuario, contrasena, rol, sucursalId);
    }

    private Usuario usuarioGuardado() {
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        return guardado.getValue();
    }
}
