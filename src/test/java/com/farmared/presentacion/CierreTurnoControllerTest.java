package com.farmared.presentacion;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.farmared.dominio.excepcion.CierreTurnoDuplicadoException;
import com.farmared.dominio.modelo.ResultadoCierre;
import com.farmared.dominio.modelo.Rol;
import com.farmared.servicio.CierreTurnoService;
import com.farmared.servicio.dto.DatosTurno;
import com.farmared.servicio.dto.SolicitudCierreTurno;

@WebMvcTest(CierreTurnoController.class)
class CierreTurnoControllerTest extends PruebaDeControlador {

    @MockitoBean
    private CierreTurnoService cierres;

    @Test
    void cajeroConsultaTurnoAbierto() throws Exception {
        var usuario = conSesion(Rol.CAJERO);
        when(cierres.consultar(usuario)).thenReturn(DatosTurno.abierto(LocalDate.of(2026, 12, 28)));

        mockMvc.perform(get("/caja/turno").header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fecha").value("2026-12-28"))
                .andExpect(jsonPath("$.estado").value("ABIERTO"))
                .andExpect(jsonPath("$.totalVendido").doesNotExist())
                .andExpect(jsonPath("$.efectivoDeclarado").doesNotExist());
    }

    @Test
    void cajeroCierraCon201YRecibeDiferencia() throws Exception {
        var usuario = conSesion(Rol.CAJERO);
        when(cierres.cerrar(usuario, new SolicitudCierreTurno(new BigDecimal("950.00"))))
                .thenReturn(new DatosTurno(LocalDate.of(2026, 12, 28), DatosTurno.Estado.CERRADO,
                        new BigDecimal("1000.00"), new BigDecimal("950.00"), new BigDecimal("-50.00"),
                        ResultadoCierre.FALTANTE));

        mockMvc.perform(post("/caja/turno/cierre").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"efectivoDeclarado\":950.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("CERRADO"))
                .andExpect(jsonPath("$.totalVendido").value(1000.00))
                .andExpect(jsonPath("$.diferencia").value(-50.00))
                .andExpect(jsonPath("$.resultado").value("FALTANTE"));
    }

    @Test
    void cierreDuplicadoDevuelve409ConMensajeDeNegocio() throws Exception {
        var usuario = conSesion(Rol.CAJERO);
        when(cierres.cerrar(usuario, new SolicitudCierreTurno(new BigDecimal("0.00"))))
                .thenThrow(new CierreTurnoDuplicadoException());

        mockMvc.perform(post("/caja/turno/cierre").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{\"efectivoDeclarado\":0.00}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CIERRE_TURNO_DUPLICADO"))
                .andExpect(jsonPath("$.mensaje").value("Ya existe un cierre para esta fecha."));
    }

    @Test
    void efectivoEsObligatorio() throws Exception {
        conSesion(Rol.CAJERO);

        mockMvc.perform(post("/caja/turno/cierre").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.efectivoDeclarado").exists());
        verifyNoInteractions(cierres);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "1.001", "100000000.00"})
    void efectivoNegativoConMasDeDosDecimalesOMayorAlMaximoDevuelve400(String monto) throws Exception {
        conSesion(Rol.CAJERO);

        mockMvc.perform(post("/caja/turno/cierre").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"efectivoDeclarado\":" + monto + "}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cierres);
    }

    @Test
    void solicitudSinBodyDevuelve400() throws Exception {
        conSesion(Rol.CAJERO);
        mockMvc.perform(post("/caja/turno/cierre").header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cierres);
    }

    @Test
    void usuarioSinAutenticacionDevuelve401() throws Exception {
        mockMvc.perform(get("/caja/turno")).andExpect(status().isUnauthorized());
        verifyNoInteractions(cierres);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "CAJERO", mode = EnumSource.Mode.EXCLUDE)
    void soloCajeroPuedeUsarCaja(Rol rol) throws Exception {
        conSesion(rol);
        mockMvc.perform(get("/caja/turno").header("Authorization", TOKEN)).andExpect(status().isForbidden());
        verifyNoInteractions(cierres);
    }
}
