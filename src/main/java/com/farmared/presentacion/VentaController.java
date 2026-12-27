package com.farmared.presentacion;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.farmared.dominio.modelo.Venta.Estado;
import com.farmared.servicio.VentaService;
import com.farmared.servicio.dto.AnulacionRegistrada;
import com.farmared.servicio.dto.ConfirmacionVenta;
import com.farmared.servicio.dto.DatosVenta;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.ProductoParaVenta;
import com.farmared.servicio.dto.SolicitudAnulacion;
import com.farmared.servicio.dto.UsuarioActual;
import com.farmared.servicio.dto.VentaRegistrada;

@RestController
@RequestMapping("/ventas")
public class VentaController {

    private final VentaService ventas;

    public VentaController(VentaService ventas) {
        this.ventas = ventas;
    }

    @GetMapping("/productos")
    @PreAuthorize("hasRole('CAJERO')")
    public List<ProductoParaVenta> buscarProductos(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "texto", defaultValue = "") String texto) {
        return ventas.buscarProductos(usuario, texto);
    }

    @PostMapping
    @PreAuthorize("hasRole('CAJERO')")
    @ResponseStatus(HttpStatus.CREATED)
    public VentaRegistrada confirmar(@AuthenticationPrincipal UsuarioActual usuario,
            @Valid @RequestBody ConfirmacionVenta solicitud) {
        return ventas.confirmar(usuario, solicitud);
    }

    @PostMapping("/{id}/anulacion")
    @PreAuthorize("hasRole('GERENTE')")
    public AnulacionRegistrada anular(@PathVariable Long id, @AuthenticationPrincipal UsuarioActual usuario,
            @Valid @RequestBody SolicitudAnulacion solicitud) {
        return ventas.anular(id, solicitud, usuario);
    }

    @GetMapping
    @PreAuthorize("hasRole('GERENTE')")
    public Pagina<DatosVenta> consultar(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "id", required = false) Long id,
            @RequestParam(name = "fecha", required = false) LocalDate fecha,
            @RequestParam(name = "estado", required = false) Estado estado,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return ventas.consultar(usuario, id, fecha, estado, pagina, tamanio);
    }
}
