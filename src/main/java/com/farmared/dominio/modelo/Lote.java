package com.farmared.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import com.farmared.dominio.excepcion.DatoInvalidoException;

@Entity
public class Lote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String numero;
    private int cantidad;
    private BigDecimal costo;
    private LocalDate fechaVencimiento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Producto producto;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Sucursal sucursal;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Proveedor proveedor;

    /** Lo necesita JPA. */
    protected Lote() {
    }

    public Lote(String numero, int cantidad, BigDecimal costo, LocalDate fechaVencimiento, Producto producto,
            Sucursal sucursal, Proveedor proveedor) {
        if (numero == null || numero.isBlank()) {
            throw new DatoInvalidoException("numero", "Escribe el número de lote.");
        }
        if (cantidad <= 0) {
            throw new DatoInvalidoException("cantidad", "La cantidad debe ser mayor que cero.");
        }
        if (costo == null || costo.signum() <= 0) {
            throw new DatoInvalidoException("costo", "El costo debe ser mayor que cero.");
        }
        this.numero = numero.strip();
        this.cantidad = cantidad;
        this.costo = costo;
        this.fechaVencimiento = fechaVencimiento;
        this.producto = producto;
        this.sucursal = sucursal;
        this.proveedor = proveedor;
    }

    public Long getId() {
        return id;
    }

    public String getNumero() {
        return numero;
    }

    public int getCantidad() {
        return cantidad;
    }

    public BigDecimal getCosto() {
        return costo;
    }

    public LocalDate getFechaVencimiento() {
        return fechaVencimiento;
    }

    public Producto getProducto() {
        return producto;
    }

    public Sucursal getSucursal() {
        return sucursal;
    }

    public Proveedor getProveedor() {
        return proveedor;
    }
}
