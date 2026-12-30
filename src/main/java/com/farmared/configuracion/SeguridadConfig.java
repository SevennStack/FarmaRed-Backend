package com.farmared.configuracion;

import java.time.Clock;
import java.time.ZoneId;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.servicio.AutenticacionService;

/**
 * Pide un token en cada ruta. El rol permitido se indica en cada controlador con {@code @PreAuthorize}.
 */
@Configuration
@EnableMethodSecurity
public class SeguridadConfig {

    /** Toda ruta pide token, excepto las que se listan aquí. */
    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, AutenticacionService autenticacion,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errores) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                // El token va en un encabezado y no en una cookie, así que no hay riesgo de CSRF
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rutas -> rutas
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/estado").permitAll()
                        .requestMatchers(HttpMethod.POST, "/autenticacion/inicio").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(error -> error
                        .authenticationEntryPoint((solicitud, respuesta, causa) -> errores
                                .resolveException(solicitud, respuesta, null, new SesionInvalidaException())))
                .addFilterBefore(new FiltroAutenticacion(autenticacion), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    PasswordEncoder codificadorDeContrasenas() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Los servicios piden la hora aquí, para que las pruebas puedan fijarla. La zona no depende del servidor: uno en
     * UTC cambiaría de día a las 18:00 y daría por vencido un lote que todavía se puede vender.
     */
    @Bean
    Clock reloj() {
        return Clock.system(ZoneId.of("America/Guatemala"));
    }
}
