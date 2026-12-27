package com.farmared.presentacion;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.modelo.EstadoAlerta;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.LoteService;
import com.farmared.servicio.dto.DatosAlertaLote;
import com.farmared.servicio.dto.DatosExistencia;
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
    void gerente_consultaExistenciasDeOtraSucursal() throws Exception {
        conSesion(Rol.GERENTE);
        when(lotes.consultarExistencias(3L, 2L)).thenReturn(List.of(
                new DatosExistencia(3L, "MED-001", "Amoxicilina", "Caja de 21", 2L, "Norte", 50, 10,
                        List.of())));

        mockMvc.perform(get("/lotes/existencias").param("productoId", "3").param("sucursalId", "2")
                .header("Authorization", TOKEN)).andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"productoId":3,"codigo":"MED-001","producto":"Amoxicilina","presentacion":"Caja de 21",
                          "sucursalId":2,"sucursal":"Norte","disponibles":50,"vencidas":10,"lotes":[]}]"""));

        verify(lotes).consultarExistencias(3L, 2L);
    }

    @Test
    void gerente_consultaExistenciasConUnSoloFiltro() throws Exception {
        conSesion(Rol.GERENTE);

        mockMvc.perform(get("/lotes/existencias").param("sucursalId", "2").header("Authorization", TOKEN))
                .andExpect(status().isOk());

        verify(lotes).consultarExistencias(null, 2L);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "GERENTE", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarExistencias(Rol rol) throws Exception {
        conSesion(rol);

        mockMvc.perform(get("/lotes/existencias").param("productoId", "3").header("Authorization", TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(lotes);
    }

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

    // HU-14 C1 y C3
    @Test
    void gerente_consultaLasAlertasDeSuSucursal() throws Exception {
        // Dado un gerente con sesión, con un lote vencido y otro por vencer
        UsuarioActual gerente = conSesion(Rol.GERENTE);
        when(lotes.consultarAlertas(gerente)).thenReturn(List.of(
                new DatosAlertaLote(6L, 4L, "Ibuprofeno", "IBU-01", 6, LocalDate.of(2026, 1, 9), -1,
                        EstadoAlerta.VENCIDO),
                new DatosAlertaLote(3L, 1L, "Amoxicilina", "AMO-01", 18, LocalDate.of(2026, 2, 9), 30,
                        EstadoAlerta.POR_VENCER)));

        // Cuando consulta las alertas, entonces recibe los datos de cada lote y su estado
        mockMvc.perform(get("/lotes/alertas").header("Authorization", TOKEN)).andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": 6, "productoId": 4, "producto": "Ibuprofeno", "numero": "IBU-01", "cantidad": 6,
                          "fechaVencimiento": "2026-01-09", "diasRestantes": -1, "estado": "VENCIDO"},
                         {"id": 3, "productoId": 1, "producto": "Amoxicilina", "numero": "AMO-01", "cantidad": 18,
                          "fechaVencimiento": "2026-02-09", "diasRestantes": 30, "estado": "POR_VENCER"}]"""));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "GERENTE", mode = EnumSource.Mode.EXCLUDE)
    void otroRol_noPuedeConsultarLasAlertas(Rol rol) throws Exception {
        // Dado un usuario que no es gerente
        conSesion(rol);

        // Cuando consulta las alertas, entonces responde 403
        mockMvc.perform(get("/lotes/alertas").header("Authorization", TOKEN)).andExpect(status().isForbidden());

        verifyNoInteractions(lotes);
    }

    @Test
    void gerente_sigueSinPoderConsultarElRegistroDeLotes() throws Exception {
        // Dado un gerente, que solo puede ver las alertas
        conSesion(Rol.GERENTE);

        // Cuando consulta los lotes del bodeguero, entonces responde 403
        mockMvc.perform(get("/lotes").header("Authorization", TOKEN)).andExpect(status().isForbidden());

        verifyNoInteractions(lotes);
    }

    private org.springframework.test.web.servlet.ResultActions registrar(String contenido) throws Exception {
        return mockMvc.perform(post("/lotes").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(contenido));
    }
}
