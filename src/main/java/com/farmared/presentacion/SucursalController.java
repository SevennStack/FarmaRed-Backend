package com.farmared.presentacion;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.SucursalService;
import com.farmared.servicio.dto.DatosSucursal;

@RestController
@RequestMapping("/sucursales")
@PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
public class SucursalController {

    private final SucursalService sucursales;

    public SucursalController(SucursalService sucursales) {
        this.sucursales = sucursales;
    }

    @GetMapping
    public List<DatosSucursal> consultar() {
        return sucursales.consultar();
    }
}
