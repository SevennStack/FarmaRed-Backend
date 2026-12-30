package com.farmared.dominio.modelo;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Un inicio de sesión. Permite anular su token antes de que venza. */
@Entity
public class Sesion {

    /** Es también el identificador del token (jti). */
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario usuario;
    private LocalDateTime fechaInicio;
    private LocalDateTime fechaVencimiento;
    private LocalDateTime fechaCierre;

    /** Lo necesita JPA. */
    protected Sesion() {
    }

    public Sesion(Usuario usuario, LocalDateTime fechaInicio, LocalDateTime fechaVencimiento) {
        this.id = UUID.randomUUID();
        this.usuario = usuario;
        this.fechaInicio = fechaInicio;
        this.fechaVencimiento = fechaVencimiento;
    }

    public void cerrar(LocalDateTime ahora) {
        if (fechaCierre == null) {
            fechaCierre = ahora;
        }
    }

    public boolean estaActiva(LocalDateTime ahora) {
        return fechaCierre == null && ahora.isBefore(fechaVencimiento);
    }

    public UUID getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public LocalDateTime getFechaInicio() {
        return fechaInicio;
    }

    public LocalDateTime getFechaVencimiento() {
        return fechaVencimiento;
    }

    public LocalDateTime getFechaCierre() {
        return fechaCierre;
    }
}
