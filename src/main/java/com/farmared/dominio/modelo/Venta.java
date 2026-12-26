package com.farmared.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;

@Entity
public class Venta {

    private enum Estado {
        REGISTRADA, ANULADA
    }

    private static final BigDecimal IMPORTE_MAXIMO = new BigDecimal("99999999.99");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private LocalDateTime fechaHora;
    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal descuento = BigDecimal.ZERO;
    private BigDecimal total = BigDecimal.ZERO;
    @Enumerated(EnumType.STRING)
    private Estado estado = Estado.REGISTRADA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario cajero;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Sucursal sucursal;
    @OneToMany(mappedBy = "venta", cascade = CascadeType.PERSIST)
    private List<DetalleVenta> detalles = new ArrayList<>();

    protected Venta() {
    }

    public Venta(Usuario cajero, LocalDateTime fechaHora) {
        this.cajero = cajero;
        this.sucursal = cajero.getSucursal();
        this.fechaHora = fechaHora;
    }

    /** Recibe los lotes elegibles bloqueados y ordenados por vencimiento. */
    public void agregar(Producto producto, int cantidad, List<Lote> lotes) {
        long disponible = lotes.stream().mapToLong(Lote::getCantidad).sum();
        if (cantidad > disponible) {
            throw new ExistenciaInsuficienteException(producto.getNombre(), sucursal.getNombre(), disponible);
        }
        BigDecimal nuevoSubtotal = subtotal.add(producto.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
        if (nuevoSubtotal.compareTo(IMPORTE_MAXIMO) > 0) {
            throw new DatoInvalidoException("lineas", "El total supera el máximo permitido para una venta.");
        }
        detalles.add(new DetalleVenta(this, producto, cantidad, lotes));
        subtotal = nuevoSubtotal;
        total = nuevoSubtotal;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTotal() {
        return total;
    }
}
