package com.farmared.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.farmared.Datos;
import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.dominio.modelo.Rol;
import com.farmared.dominio.modelo.Sesion;

class TokenServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Guatemala");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 1, 5, 8, 0);
    private static final Clock RELOJ = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
    private static final String CLAVE = "clave-de-prueba-con-mas-de-32-caracteres";

    private final TokenService tokens = new TokenService(CLAVE, RELOJ);
    private final Sesion sesion = new Sesion(
            Datos.usuario(1, "jperez", "cifrada-secreta", Rol.CAJERO, Datos.sucursal(3, "Sur")),
            AHORA, AHORA.plusHours(8));

    @Test
    void tokenRecienCreado_devuelveSuSesion() {
        // Dado un token recién creado, cuando se lee, entonces devuelve su sesión
        assertEquals(sesion.getId(), tokens.leerSesion(tokens.crear(sesion)));
    }

    @Test
    void token_llevaUsuarioRolYSucursalSinLaContrasena() {
        // Dada la sesión de un cajero, cuando se crea su token
        String contenido = new String(Base64.getUrlDecoder().decode(tokens.crear(sesion).split("\\.")[1]),
                StandardCharsets.UTF_8);

        // Entonces lleva el usuario, el rol y la sucursal, pero no la contraseña
        assertTrue(contenido.contains("\"sub\":\"jperez\""));
        assertTrue(contenido.contains("\"rol\":\"CAJERO\""));
        assertTrue(contenido.contains("\"sucursal\":3"));
        assertFalse(contenido.contains("cifrada-secreta"));
    }

    @Test
    void tokenVencido_esRechazado() {
        // Dado un token creado hace más de ocho horas
        String token = tokens.crear(sesion);
        TokenService ochoHorasDespues = new TokenService(CLAVE, Clock.offset(RELOJ, Duration.ofHours(8).plusSeconds(1)));

        // Cuando se lee, entonces se rechaza
        assertThrows(SesionInvalidaException.class, () -> ochoHorasDespues.leerSesion(token));
    }

    @Test
    void tokenFirmadoConOtraClave_esRechazado() {
        // Dado un token firmado con otra clave
        String ajeno = new TokenService("otra-clave-de-prueba-de-mas-de-32-caracteres", RELOJ).crear(sesion);

        // Cuando se lee, entonces se rechaza
        assertThrows(SesionInvalidaException.class, () -> tokens.leerSesion(ajeno));
    }

    @Test
    void tokenConElRolAlterado_esRechazado() {
        // Dado un token al que le cambiaron el rol de cajero por el de gerente
        String[] partes = tokens.crear(sesion).split("\\.");
        String contenido = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8)
                .replace("CAJERO", "GERENTE");
        String alterado = partes[0] + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(contenido.getBytes(StandardCharsets.UTF_8)) + "." + partes[2];

        // Cuando se lee, entonces se rechaza
        assertThrows(SesionInvalidaException.class, () -> tokens.leerSesion(alterado));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-es-un-token", "a.b.c"})
    void textoQueNoEsUnToken_esRechazado(String texto) {
        // Dado un texto que no es un token, cuando se lee, entonces se rechaza
        assertThrows(SesionInvalidaException.class, () -> tokens.leerSesion(texto));
    }

    @Test
    void claveCorta_impideArrancar() {
        // Dada una clave demasiado corta, cuando se crea el servicio, entonces falla
        assertThrows(IllegalStateException.class, () -> new TokenService("corta", RELOJ));
    }
}
