package com.farmared.presentacion;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.servicio.ProductoService;
import com.farmared.servicio.dto.DatosAlertaProducto;
import com.farmared.servicio.dto.DatosProducto;
import com.farmared.servicio.dto.SolicitudProducto;
import com.farmared.servicio.dto.UsuarioActual;

@RestController
@RequestMapping("/productos")
public class ProductoController {

    private final ProductoService productos;

    public ProductoController(ProductoService productos) {
        this.productos = productos;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR_GENERAL', 'GERENTE', 'BODEGUERO')")
    public List<DatosProducto> consultar(@RequestParam(name = "texto", defaultValue = "") String texto,
            @RequestParam(name = "categoria", defaultValue = "") String categoria) {
        return productos.consultar(texto, categoria);
    }

    @GetMapping("/categorias")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR_GENERAL', 'GERENTE', 'BODEGUERO')")
    public List<String> consultarCategorias() {
        return productos.consultarCategorias();
    }

    @GetMapping("/alertas")
    @PreAuthorize("hasRole('GERENTE')")
    public List<DatosAlertaProducto> consultarAlertas(@AuthenticationPrincipal UsuarioActual usuario) {
        return productos.consultarAlertas(usuario);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
    @ResponseStatus(HttpStatus.CREATED)
    public DatosProducto registrar(@Valid @RequestBody SolicitudProducto datos) {
        return productos.registrar(datos);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
    public DatosProducto modificar(@PathVariable("id") Long id, @Valid @RequestBody SolicitudProducto datos) {
        return productos.modificar(id, datos);
    }

    @PatchMapping("/{id}/baja")
    @PreAuthorize("hasRole('ADMINISTRADOR_GENERAL')")
    public DatosProducto darDeBaja(@PathVariable("id") Long id) {
        return productos.darDeBaja(id);
    }
}
