package com.farmared.dominio.modelo;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import com.farmared.dominio.excepcion.DatoInvalidoException;

@Entity
public class Traslado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private int cantidad;
    @Enumerated(EnumType.STRING)
    private EstadoTraslado estado;
    /** Solo tiene valor si el traslado fue rechazado. */
    private String motivoRechazo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Producto producto;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Sucursal origen;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Sucursal destino;

    /** Lo necesita JPA. */
    protected Traslado() {
    }

    /** Todo traslado empieza como solicitado (RN-5). */
    public Traslado(int cantidad, Producto producto, Sucursal origen, Sucursal destino) {
        if (cantidad <= 0) {
            throw new DatoInvalidoException("cantidad", "La cantidad debe ser mayor que cero.");
        }
        if (origen.getId().equals(destino.getId())) {
            throw new DatoInvalidoException("origenId", "El origen y el destino deben ser distintos.");
        }
        this.cantidad = cantidad;
        this.producto = producto;
        this.origen = origen;
        this.destino = destino;
        this.estado = EstadoTraslado.SOLICITADO;
    }

    public Long getId() {
        return id;
    }

    public int getCantidad() {
        return cantidad;
    }

    public EstadoTraslado getEstado() {
        return estado;
    }

    public String getMotivoRechazo() {
        return motivoRechazo;
    }

    public Producto getProducto() {
        return producto;
    }

    public Sucursal getOrigen() {
        return origen;
    }

    public Sucursal getDestino() {
        return destino;
    }
}
