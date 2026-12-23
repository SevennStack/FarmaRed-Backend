package com.farmared.presentacion;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.dominio.modelo.Rol;

@WebMvcTest(PermisosDeControladoresTest.SoloAdministrador.class)
@Import(PermisosDeControladoresTest.SoloAdministrador.class)
class PermisosDeControladoresTest extends PruebaDeControlador {

    /** Los puede usar cualquier persona o cualquier usuario con sesión. */
    private static final Set<Class<?>> SIN_ROL = Set.of(EstadoController.class, AutenticacionController.class);

    @Test
    void rolPermitido_puedeOperar() throws Exception {
        // Dado un administrador general con sesión
        conSesion(Rol.ADMINISTRADOR_GENERAL);

        // Cuando usa una operación de su rol, entonces responde 200
        mockMvc.perform(post("/prueba-permisos").header("Authorization", TOKEN)).andExpect(status().isOk());
    }

    @Test
    void rolSinPermiso_responde403() throws Exception {
        // Dado un cajero con sesión
        conSesion(Rol.CAJERO);

        // Cuando usa una operación del administrador general
        mockMvc.perform(post("/prueba-permisos").header("Authorization", TOKEN))
                // Entonces responde 403 con el mensaje
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Tu rol no permite hacer esta operación."));
    }

    @Test
    void todoControlador_indicaQueRolesLoUsan() throws Exception {
        // Dados todos los controladores del proyecto
        ClassPathScanningCandidateComponentProvider buscador = new ClassPathScanningCandidateComponentProvider(false);
        buscador.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        // Cuando se buscan las operaciones que no indican su rol
        List<String> sinPermiso = new ArrayList<>();
        for (BeanDefinition definicion : buscador.findCandidateComponents("com.farmared.presentacion")) {
            Class<?> controlador = Class.forName(definicion.getBeanClassName());
            if (SIN_ROL.contains(controlador) || controlador.isAnnotationPresent(PreAuthorize.class)) {
                continue;
            }
            for (Method metodo : controlador.getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(metodo, RequestMapping.class)
                        && !metodo.isAnnotationPresent(PreAuthorize.class)) {
                    sinPermiso.add(controlador.getSimpleName() + "." + metodo.getName());
                }
            }
        }

        // Entonces no hay ninguna
        assertTrue(sinPermiso.isEmpty(), "Falta @PreAuthorize en: " + sinPermiso);
    }

    @RestController
    @PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
    static class SoloAdministrador {

        @PostMapping("/prueba-permisos")
        void operar() {
        }
    }
}
