package com.farmared.presentacion;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.farmared.servicio.TrasladoService;
import com.farmared.servicio.dto.DatosTraslado;
import com.farmared.servicio.dto.Pagina;
import com.farmared.servicio.dto.RechazoTraslado;
import com.farmared.servicio.dto.SolicitudTraslado;
import com.farmared.servicio.dto.UsuarioActual;

@RestController
@RequestMapping("/traslados")
public class TrasladoController {

    private final TrasladoService traslados;

    public TrasladoController(TrasladoService traslados) {
        this.traslados = traslados;
    }

    @PostMapping
    @PreAuthorize("hasRole('GERENTE')")
    @ResponseStatus(HttpStatus.CREATED)
    public DatosTraslado solicitar(@Valid @RequestBody SolicitudTraslado datos,
            @AuthenticationPrincipal UsuarioActual usuario) {
        return traslados.solicitar(datos, usuario);
    }

    @GetMapping("/solicitudes")
    @PreAuthorize("hasRole('GERENTE')")
    public Pagina<DatosTraslado> consultarSolicitudes(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return traslados.consultarSolicitudes(usuario, pagina, tamanio);
    }

    @GetMapping("/mis-solicitudes")
    @PreAuthorize("hasRole('GERENTE')")
    public Pagina<DatosTraslado> consultarMisSolicitudes(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return traslados.consultarMisSolicitudes(usuario, pagina, tamanio);
    }

    @PatchMapping("/{id}/aprobacion")
    @PreAuthorize("hasRole('GERENTE')")
    public DatosTraslado aprobar(@PathVariable("id") Long id, @AuthenticationPrincipal UsuarioActual usuario) {
        return traslados.aprobar(id, usuario);
    }

    @PatchMapping("/{id}/rechazo")
    @PreAuthorize("hasRole('GERENTE')")
    public DatosTraslado rechazar(@PathVariable("id") Long id, @Valid @RequestBody RechazoTraslado datos,
            @AuthenticationPrincipal UsuarioActual usuario) {
        return traslados.rechazar(id, datos, usuario);
    }

    @GetMapping("/envios")
    @PreAuthorize("hasRole('BODEGUERO')")
    public Pagina<DatosTraslado> consultarEnvios(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return traslados.consultarEnvios(usuario, pagina, tamanio);
    }

    @PatchMapping("/{id}/envio")
    @PreAuthorize("hasRole('BODEGUERO')")
    public DatosTraslado enviar(@PathVariable("id") Long id, @AuthenticationPrincipal UsuarioActual usuario) {
        return traslados.enviar(id, usuario);
    }

    @GetMapping("/recepciones")
    @PreAuthorize("hasRole('BODEGUERO')")
    public Pagina<DatosTraslado> consultarRecepciones(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return traslados.consultarRecepciones(usuario, pagina, tamanio);
    }

    @PatchMapping("/{id}/recepcion")
    @PreAuthorize("hasRole('BODEGUERO')")
    public DatosTraslado recibir(@PathVariable("id") Long id, @AuthenticationPrincipal UsuarioActual usuario) {
        return traslados.recibir(id, usuario);
    }
}
