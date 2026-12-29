package com.farmared.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import com.farmared.dominio.excepcion.DatoInvalidoException;

@Entity
public class Lote {

    /** Días de anticipación con los que se avisa que un lote vence (RN-16). */
    public static final int DIAS_DE_ALERTA = 30;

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

    /** Cero si vence hoy; negativo si ya venció. */
    public long diasRestantes(LocalDate hoy) {
        return ChronoUnit.DAYS.between(hoy, fechaVencimiento);
    }

    /** Se puede vender hasta el día de su vencimiento inclusive; al día siguiente está vencido (SUP-5). */
    public EstadoAlerta estadoAlerta(LocalDate hoy) {
        return fechaVencimiento.isBefore(hoy) ? EstadoAlerta.VENCIDO : EstadoAlerta.POR_VENCER;
    }

    public void descontar(int unidades) {
        if (unidades <= 0 || unidades > cantidad) {
            throw new DatoInvalidoException("cantidad", "La salida debe ser positiva y no superar lo que queda en el lote.");
        }
        cantidad -= unidades;
    }

    /** Restaura unidades vendidas, aunque el lote haya vencido o quedado en cero. */
    public void restaurar(int unidades) {
        if (unidades <= 0) {
            throw new DatoInvalidoException("cantidad", "La devolución debe ser positiva.");
        }
        if (cantidad < 0) {
            throw new DatoInvalidoException("cantidad", "La existencia actual del lote no es válida.");
        }
        if (unidades > Integer.MAX_VALUE - cantidad) {
            throw new DatoInvalidoException("cantidad", "La devolución supera el máximo permitido para el lote.");
        }
        cantidad += unidades;
    }

    /** Lote que recibe otra sucursal: conserva número, costo, vencimiento y proveedor (SUP-11). */
    public Lote trasladarA(Sucursal destino, int unidades) {
        return new Lote(numero, unidades, costo, fechaVencimiento, producto, destino, proveedor);
    }

    /** Suma las unidades de un traslado al lote que la sucursal ya tenía. */
    public void recibir(int unidades) {
        if (unidades <= 0 || unidades > Integer.MAX_VALUE - cantidad) {
            throw new DatoInvalidoException("cantidad",
                    "La entrada debe ser positiva y no superar el máximo permitido para el lote.");
        }
        cantidad += unidades;
    }

    /** Dos lotes con el mismo número solo se juntan si también coincide lo demás. */
    public boolean tieneLosMismosDatos(Lote otro) {
        return numero.equalsIgnoreCase(otro.getNumero()) && costo.compareTo(otro.getCosto()) == 0
                && fechaVencimiento.equals(otro.getFechaVencimiento())
                && proveedor.getId().equals(otro.getProveedor().getId());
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
