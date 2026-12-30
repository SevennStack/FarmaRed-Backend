package com.farmared.dominio.modelo;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Fecha y responsable de un paso del traslado. */
@Entity
public class CambioEstadoTraslado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Traslado traslado;
    @Enumerated(EnumType.STRING)
    private EstadoTraslado estado;
    private LocalDateTime fechaHora;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario responsable;

    /** Lo necesita JPA. */
    protected CambioEstadoTraslado() {
    }

    /** Registra el estado que el traslado tiene en este momento. */
    public CambioEstadoTraslado(Traslado traslado, Usuario responsable, LocalDateTime fechaHora) {
        this.traslado = traslado;
        this.estado = traslado.getEstado();
        this.responsable = responsable;
        this.fechaHora = fechaHora;
    }

    public Long getId() {
        return id;
    }

    public Traslado getTraslado() {
        return traslado;
    }

    public EstadoTraslado getEstado() {
        return estado;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Usuario getResponsable() {
        return responsable;
    }
}
