package com.farmared.servicio;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.dominio.modelo.Sesion;
import com.farmared.dominio.modelo.Usuario;

/** Crea y comprueba los tokens JWT. No consulta si la sesión sigue abierta. */
@Service
public class TokenService {

    /** HS256 exige una clave de 256 bits o más. */
    private static final int BYTES_MINIMOS = 32;

    private final Clock reloj;
    private final JwtEncoder codificador;
    private final NimbusJwtDecoder decodificador;

    public TokenService(@Value("${farmared.jwt.clave}") String clave, Clock reloj) {
        byte[] bytes = clave.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < BYTES_MINIMOS) {
            throw new IllegalStateException("FARMARED_JWT_CLAVE debe tener al menos 32 caracteres.");
        }
        SecretKey claveSecreta = new SecretKeySpec(bytes, "HmacSHA256");
        this.reloj = reloj;
        this.codificador = new NimbusJwtEncoder(new ImmutableSecret<>(claveSecreta));
        this.decodificador = NimbusJwtDecoder.withSecretKey(claveSecreta).macAlgorithm(MacAlgorithm.HS256).build();
        JwtTimestampValidator vencimiento = new JwtTimestampValidator(Duration.ZERO);
        vencimiento.setClock(reloj);
        this.decodificador.setJwtValidator(vencimiento);
    }

    /** El contenido del token se puede leer, por eso no lleva datos secretos. */
    public String crear(Sesion sesion) {
        Usuario usuario = sesion.getUsuario();
        JwtClaimsSet.Builder datos = JwtClaimsSet.builder()
                .id(sesion.getId().toString())
                .subject(usuario.getNombreUsuario())
                .issuedAt(instante(sesion.getFechaInicio()))
                .expiresAt(instante(sesion.getFechaVencimiento()))
                .claim("rol", usuario.getRol().name());
        if (usuario.getSucursal() != null) {
            datos.claim("sucursal", usuario.getSucursal().getId());
        }
        JwsHeader encabezado = JwsHeader.with(MacAlgorithm.HS256).build();
        return codificador.encode(JwtEncoderParameters.from(encabezado, datos.build())).getTokenValue();
    }

    /** Comprueba la firma y el vencimiento, y devuelve el identificador de la sesión. */
    public UUID leerSesion(String token) {
        try {
            return UUID.fromString(decodificador.decode(token).getId());
        } catch (JwtException | IllegalArgumentException | NullPointerException error) {
            throw new SesionInvalidaException();
        }
    }

    private Instant instante(LocalDateTime fecha) {
        return fecha.atZone(reloj.getZone()).toInstant();
    }
}
