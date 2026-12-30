package com.farmared.dominio.modelo;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.Column;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

import com.farmared.dominio.excepcion.DatoInvalidoException;

/** Auditoría de la única anulación permitida para una venta. */
@Entity
public class Anulacion {

    @Id
    @Column(name = "venta_id")
    private Long ventaId;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "venta_id")
    private Venta venta;
    @Column(length = 250, nullable = false)
    private String motivo;
    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gerente_id")
    private Usuario gerente;

    protected Anulacion() {
    }

    public Anulacion(Venta venta, String motivo, LocalDateTime fechaHora, Usuario gerente) {
        if (venta == null || motivo == null || motivo.isBlank() || motivo.strip().length() > 250
                || fechaHora == null || gerente == null) {
            throw new DatoInvalidoException("motivo", "Los datos de anulación no son válidos.");
        }
        this.venta = venta;
        this.motivo = motivo.strip();
        this.fechaHora = fechaHora;
        this.gerente = gerente;
    }

    public Long getVentaId() {
        return ventaId;
    }

    public Venta getVenta() {
        return venta;
    }

    public String getMotivo() {
        return motivo;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Usuario getGerente() {
        return gerente;
    }
}
