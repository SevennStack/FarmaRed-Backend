package com.farmared.servicio.dto;

import com.farmared.dominio.modelo.EstadoTraslado;
import com.farmared.dominio.modelo.Traslado;

/** @param motivoRechazo vacío si el traslado no fue rechazado */
public record DatosTraslado(Long id, Long productoId, String producto, Long origenId, String origen, Long destinoId,
        String destino, int cantidad, EstadoTraslado estado, String motivoRechazo) {

    public DatosTraslado(Traslado traslado) {
        this(traslado.getId(), traslado.getProducto().getId(), traslado.getProducto().getNombre(),
                traslado.getOrigen().getId(), traslado.getOrigen().getNombre(), traslado.getDestino().getId(),
                traslado.getDestino().getNombre(), traslado.getCantidad(), traslado.getEstado(),
                traslado.getMotivoRechazo());
    }
}
