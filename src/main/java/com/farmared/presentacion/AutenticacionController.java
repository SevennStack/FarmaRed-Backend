package com.farmared.presentacion;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.AutenticacionService;
import com.farmared.servicio.dto.InicioSesion;
import com.farmared.servicio.dto.SesionIniciada;

@RestController
@RequestMapping("/autenticacion")
public class AutenticacionController {

    private final AutenticacionService autenticacion;

    public AutenticacionController(AutenticacionService autenticacion) {
        this.autenticacion = autenticacion;
    }

    @PostMapping("/inicio")
    public SesionIniciada iniciarSesion(@Valid @RequestBody InicioSesion datos) {
        return autenticacion.iniciarSesion(datos);
    }
}
