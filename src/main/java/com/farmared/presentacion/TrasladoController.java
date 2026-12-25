package com.farmared.presentacion;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.farmared.servicio.TrasladoService;
import com.farmared.servicio.dto.DatosTraslado;
import com.farmared.servicio.dto.SolicitudTraslado;
import com.farmared.servicio.dto.UsuarioActual;

@RestController
@RequestMapping("/traslados")
@PreAuthorize("hasRole('GERENTE')")
public class TrasladoController {

    private final TrasladoService traslados;

    public TrasladoController(TrasladoService traslados) {
        this.traslados = traslados;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DatosTraslado solicitar(@Valid @RequestBody SolicitudTraslado datos,
            @AuthenticationPrincipal UsuarioActual usuario) {
        return traslados.solicitar(datos, usuario);
    }
}
