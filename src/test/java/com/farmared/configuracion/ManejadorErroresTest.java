package com.farmared.configuracion;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.function.Supplier;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.dominio.excepcion.DatoDuplicadoException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;

class ManejadorErroresTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ControladorDePrueba())
            .setControllerAdvice(new ManejadorErrores())
            .build();

    @Test
    void reglaViolada_respondeConflictoConCodigoYMensaje() throws Exception {
        // Dada una operación que viola una regla, cuando se solicita
        mockMvc.perform(get("/prueba/duplicado"))
                // Entonces responde 409 con el código y el mensaje
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("DATO_DUPLICADO"))
                .andExpect(jsonPath("$.mensaje").value("El código ya existe."));
    }

    @Test
    void registroInexistente_respondeNoEncontrado() throws Exception {
        // Dado un registro que no existe, cuando se solicita
        mockMvc.perform(get("/prueba/inexistente"))
                // Entonces responde 404 con el mensaje
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("El producto no existe."));
    }

    @Test
    void datoInvalido_indicaElCampo() throws Exception {
        // Dada una operación con un dato inválido, cuando se solicita
        mockMvc.perform(get("/prueba/invalido"))
                // Entonces responde 400 e indica el campo
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.precio").value("El precio debe ser mayor que cero."));
    }

    @Test
    void campoObligatorioVacio_indicaElCampo() throws Exception {
        // Dado un campo obligatorio vacío, cuando se envía
        mockMvc.perform(post("/prueba").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": \" \"}"))
                // Entonces responde 400 e indica el campo
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATO_INVALIDO"))
                .andExpect(jsonPath("$.campos.nombre").value("Escribe el nombre."));
    }

    @Test
    void jsonMalEscrito_respondeSolicitudInvalida() throws Exception {
        // Dado un JSON mal escrito, cuando se envía
        mockMvc.perform(post("/prueba").contentType(MediaType.APPLICATION_JSON).content("{nombre"))
                // Entonces responde 400 como solicitud inválida
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
    }

    @Test
    void metodoNoPermitido_conservaElEstadoHttp() throws Exception {
        // Dada una ruta que no admite DELETE, cuando se usa ese método
        mockMvc.perform(delete("/prueba"))
                // Entonces responde 405
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.codigo").value("SOLICITUD_INVALIDA"));
    }

    @Test
    void rechazoDeLaBase_noMuestraDetallesInternos() throws Exception {
        // Dado un rechazo de la base de datos, cuando se hace la solicitud
        mockMvc.perform(get("/prueba/base"))
                // Entonces responde 409 sin mostrar el nombre de la restricción
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO"))
                .andExpect(content().string(not(containsString("uq_producto_codigo"))));
    }

    @Test
    void errorInesperado_noMuestraDetallesInternos() throws Exception {
        // Dado un error inesperado, cuando se hace la solicitud
        mockMvc.perform(get("/prueba/inesperado"))
                // Entonces responde 500 sin mostrar el detalle interno
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(content().string(not(containsString("detalle interno"))));
    }

    record Datos(@NotBlank(message = "Escribe el nombre.") String nombre) {
    }

    @RestController
    static class ControladorDePrueba {

        private static final Map<String, Supplier<RuntimeException>> ERRORES = Map.of(
                "duplicado", () -> new DatoDuplicadoException("El código ya existe."),
                "inexistente", () -> new NoEncontradoException("El producto no existe."),
                "invalido", () -> new DatoInvalidoException("precio", "El precio debe ser mayor que cero."),
                "base", () -> new DataIntegrityViolationException("uq_producto_codigo"),
                "inesperado", () -> new IllegalStateException("detalle interno"));

        @GetMapping("/prueba/{caso}")
        void fallar(@PathVariable("caso") String caso) {
            throw ERRORES.get(caso).get();
        }

        @PostMapping("/prueba")
        void guardar(@Valid @RequestBody Datos datos) {
        }
    }
}
