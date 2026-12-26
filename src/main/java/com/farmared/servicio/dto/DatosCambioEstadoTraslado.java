package com.farmared.servicio.dto;

import java.time.LocalDateTime;

import com.farmared.dominio.modelo.CambioEstadoTraslado;
import com.farmared.dominio.modelo.EstadoTraslado;

/** Cambio de estado de un traslado con la fecha y la persona responsable. */
public record DatosCambioEstadoTraslado(EstadoTraslado estado, LocalDateTime fechaHora, String responsable) {

    public DatosCambioEstadoTraslado(CambioEstadoTraslado cambio) {
        this(cambio.getEstado(), cambio.getFechaHora(), cambio.getResponsable().getNombreCompleto());
    }
}