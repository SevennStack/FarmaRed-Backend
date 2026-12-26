package com.farmared.presentacion;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.farmared.servicio.LoteService;
import com.farmared.servicio.dto.DatosAlertaLote;
import com.farmared.servicio.dto.DatosExistencia;
import com.farmared.servicio.dto.DatosLote;
import com.farmared.servicio.dto.RegistroLote;
import com.farmared.servicio.dto.UsuarioActual;
import com.farmared.servicio.dto.Pagina;

@RestController
@RequestMapping("/lotes")
@PreAuthorize("hasRole('BODEGUERO')")
public class LoteController {

    private final LoteService lotes;

    public LoteController(LoteService lotes) {
        this.lotes = lotes;
    }

    @GetMapping
    public Pagina<DatosLote> consultar(@AuthenticationPrincipal UsuarioActual usuario,
            @RequestParam(name = "texto", defaultValue = "") String texto,
            @RequestParam(name = "proveedorId", required = false) Long proveedorId,
            @RequestParam(name = "pagina", defaultValue = "0") int pagina,
            @RequestParam(name = "tamanio", defaultValue = "10") int tamanio) {
        return lotes.consultar(usuario, texto, proveedorId, pagina, tamanio);
    }

    @GetMapping("/existencias")
    @PreAuthorize("hasRole('GERENTE')")
    public List<DatosExistencia> consultarExistencias(
            @RequestParam(name = "productoId", required = false) Long productoId,
            @RequestParam(name = "sucursalId", required = false) Long sucursalId) {
        return lotes.consultarExistencias(productoId, sucursalId);
    }

    /** Solo del gerente: este permiso reemplaza al de la clase. */
    @GetMapping("/alertas")
    @PreAuthorize("hasRole('GERENTE')")
    public List<DatosAlertaLote> consultarAlertas(@AuthenticationPrincipal UsuarioActual usuario) {
        return lotes.consultarAlertas(usuario);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DatosLote registrar(@Valid @RequestBody RegistroLote datos,
            @AuthenticationPrincipal UsuarioActual usuario) {
        return lotes.registrar(datos, usuario);
    }
}
