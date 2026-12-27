package com.farmared.dominio.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Datos de la receta que cubre los productos recetados de una venta. */
@Entity
@Table(name = "receta")
public class Receta {

    @Id
    @Column(name = "venta_id")
    private Long ventaId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "venta_id")
    private Venta venta;

    @Column(name = "numero_colegiado", nullable = false, length = 20)
    private String numeroColegiado;

    @Column(name = "nombre_paciente", nullable = false, length = 120)
    private String nombrePaciente;

    protected Receta() {
    }

    /** Crea la receta asociada a la venta con los datos ya validados por el servicio. */
    public Receta(Venta venta, String numeroColegiado, String nombrePaciente) {
        this.venta = venta;
        this.numeroColegiado = numeroColegiado.strip();
        this.nombrePaciente = nombrePaciente.strip();
    }

    /** Devuelve la venta a la que pertenece la receta. */
    public Venta getVenta() {
        return venta;
    }

    /** Devuelve el número de colegiado registrado. */
    public String getNumeroColegiado() {
        return numeroColegiado;
    }

    /** Devuelve el nombre del paciente registrado. */
    public String getNombrePaciente() {
        return nombrePaciente;
    }
}