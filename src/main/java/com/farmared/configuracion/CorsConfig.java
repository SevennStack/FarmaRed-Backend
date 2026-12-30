package com.farmared.configuracion;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Permite que el frontend llame a la API desde otro origen, y que lea también los rechazos de seguridad. */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${farmared.cors.origenes}") List<String> origenes) {
        CorsConfiguration permisos = new CorsConfiguration();
        permisos.setAllowedOrigins(origenes);
        permisos.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        permisos.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource rutas = new UrlBasedCorsConfigurationSource();
        rutas.registerCorsConfiguration("/**", permisos);
        return rutas;
    }
}
