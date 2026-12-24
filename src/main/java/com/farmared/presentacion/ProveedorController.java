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

import com.farmared.servicio.ProveedorService;
import com.farmared.servicio.dto.DatosProveedor;
import com.farmared.servicio.dto.RegistroProveedor;

@RestController
@RequestMapping("/proveedores")
public class ProveedorController {

    private final ProveedorService proveedores;

    public ProveedorController(ProveedorService proveedores) {
        this.proveedores = proveedores;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR_GENERAL', 'BODEGUERO')")
    public List<DatosProveedor> consultar() {
        return proveedores.consultar();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public DatosProveedor registrar(@Valid @RequestBody RegistroProveedor datos) {
        return proveedores.registrar(datos);
    }
}
