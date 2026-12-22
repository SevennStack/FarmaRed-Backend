package com.farmared.presentacion;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Permite comprobar que la API responde. */
@RestController
@RequestMapping("/estado")
public class EstadoController {

    @GetMapping
    public Map<String, String> consultar() {
        return Map.of("estado", "activo");
    }
}
