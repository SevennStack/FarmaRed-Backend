package com.farmared.configuracion;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.servicio.AutenticacionService;
import com.farmared.servicio.dto.UsuarioActual;

/** Identifica al usuario por el token de la solicitud. Si no es válido, sigue sin usuario. */
class FiltroAutenticacion extends OncePerRequestFilter {

    private static final String PREFIJO = "Bearer ";

    private final AutenticacionService autenticacion;

    FiltroAutenticacion(AutenticacionService autenticacion) {
        this.autenticacion = autenticacion;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest solicitud, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        String encabezado = solicitud.getHeader(HttpHeaders.AUTHORIZATION);
        if (encabezado != null && encabezado.startsWith(PREFIJO)) {
            try {
                identificar(autenticacion.comprobar(encabezado.substring(PREFIJO.length())));
            } catch (SesionInvalidaException error) {
                SecurityContextHolder.clearContext();
            }
        }
        cadena.doFilter(solicitud, respuesta);
    }

    private static void identificar(UsuarioActual usuario) {
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(usuario, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + usuario.rol()))));
        SecurityContextHolder.setContext(contexto);
    }
}
