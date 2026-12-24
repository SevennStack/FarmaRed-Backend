package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.LoteService;
import com.farmared.servicio.dto.RegistroLote;
import com.farmared.servicio.dto.UsuarioActual;

@WebMvcTest(LoteController.class)
class LoteControllerTest extends PruebaDeControlador {

    private static final String LOTE = """
            {"productoId": 3, "numero": "L-100", "cantidad": 100, "costo": 2.50,
             "fechaVencimiento": "2026-12-31", "proveedorId": 5}""";

    @MockitoBean
    private LoteService lotes;

    @Test
    void bodeguero_registraUnLote() throws Exception {
        // Dado un bodeguero con sesión
        conSesion(Rol.BODEGUERO);

        // Cuando registra un lote válido, entonces responde 201 y delega al servicio
        registrar(LOTE).andExpect(status().isCreated());

        verify(lotes).registrar(any(RegistroLote.class), any(UsuarioActual.class));
    }

    @Test
    void gerente_noPuedeRegistrarUnLoteYNoSeGuardaNada() throws Exception {
        // Dado un gerente con sesión
        conSesion(Rol.GERENTE);

        // Cuando intenta registrar un lote, entonces responde 403
        registrar(LOTE).andExpect(status().isForbidden());

        verifyNoInteractions(lotes);
    }

    private org.springframework.test.web.servlet.ResultActions registrar(String contenido) throws Exception {
        return mockMvc.perform(post("/lotes").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
