package com.farmared.presentacion;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.farmared.servicio.CierreTurnoService;
import com.farmared.servicio.dto.DatosTurno;
import com.farmared.servicio.dto.SolicitudCierreTurno;
import com.farmared.servicio.dto.UsuarioActual;

@RestController
@RequestMapping("/caja/turno")
@PreAuthorize("hasRole('CAJERO')")
public class CierreTurnoController {

    private final CierreTurnoService cierres;

    public CierreTurnoController(CierreTurnoService cierres) {
        this.cierres = cierres;
    }

    @GetMapping
    public DatosTurno consultar(@AuthenticationPrincipal UsuarioActual usuario) {
        return cierres.consultar(usuario);
    }

    @PostMapping("/cierre")
    @ResponseStatus(HttpStatus.CREATED)
    public DatosTurno cerrar(@AuthenticationPrincipal UsuarioActual usuario,
            @Valid @RequestBody SolicitudCierreTurno solicitud) {
        return cierres.cerrar(usuario, solicitud);
    }
}
