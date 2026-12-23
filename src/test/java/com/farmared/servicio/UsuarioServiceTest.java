package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Usuario;
import com.farmared.repositorio.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final PasswordEncoder CODIFICADOR = new BCryptPasswordEncoder(4);

    @Mock
    private UsuarioRepository usuarios;

    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        servicio = new UsuarioService(usuarios, CODIFICADOR);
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

    private Usuario usuarioGuardado() {
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        return guardado.getValue();
    }
}
