package com.farmared.presentacion;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.SucursalService;
import com.farmared.servicio.dto.DatosSucursal;
import com.farmared.servicio.dto.RegistroSucursal;

@RestController
@RequestMapping("/sucursales")
public class SucursalController {

    private final SucursalService sucursales;

    public SucursalController(SucursalService sucursales) {
        this.sucursales = sucursales;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR_GENERAL', 'GERENTE')")
    public List<DatosSucursal> consultar() {
        return sucursales.consultar();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public DatosSucursal registrar(@Valid @RequestBody RegistroSucursal datos) {
        return sucursales.registrar(datos);
    }
}
