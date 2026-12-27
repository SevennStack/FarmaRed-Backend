package com.farmared.servicio.dto;

import java.time.LocalDateTime;

import com.farmared.dominio.modelo.Anulacion;
import com.farmared.dominio.modelo.Venta.Estado;

public record AnulacionRegistrada(Long ventaId, Estado estado, String motivo, LocalDateTime fechaAnulacion,
        Long gerenteId, String gerente) {

    public AnulacionRegistrada(Anulacion anulacion) {
        this(anulacion.getVenta().getId(), Estado.ANULADA, anulacion.getMotivo(), anulacion.getFechaHora(),
                anulacion.getGerente().getId(), anulacion.getGerente().getNombreCompleto());
    }
}
