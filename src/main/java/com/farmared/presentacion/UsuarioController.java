package com.farmared.presentacion;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.UsuarioService;
import com.farmared.servicio.dto.DatosUsuario;
import com.farmared.servicio.dto.RegistroUsuario;

@RestController
@RequestMapping("/usuarios")
@PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
public class UsuarioController {

    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DatosUsuario registrar(@Valid @RequestBody RegistroUsuario datos) {
        return usuarios.registrar(datos);
    }
}
