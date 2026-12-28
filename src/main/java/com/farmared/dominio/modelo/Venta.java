package com.farmared.dominio.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OneToMany;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ExistenciaInsuficienteException;
import com.farmared.dominio.excepcion.VentaYaAnuladaException;

@Entity
public class Venta {

    public enum Estado {
        REGISTRADA, ANULADA
    }

    private static final BigDecimal IMPORTE_MAXIMO = new BigDecimal("99999999.99");
    private static final BigDecimal DESCUENTO_AFILIACION = new BigDecimal("0.10");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private LocalDateTime fechaHora;
    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal descuento = BigDecimal.ZERO;
    private BigDecimal total = BigDecimal.ZERO;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tarjeta_afiliacion_id")
    private TarjetaAfiliacion tarjetaAfiliacion;
    @Enumerated(EnumType.STRING)
    private Estado estado = Estado.REGISTRADA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario cajero;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Sucursal sucursal;
    @OneToMany(mappedBy = "venta", cascade = CascadeType.PERSIST)
    private List<DetalleVenta> detalles = new ArrayList<>();
    @OneToOne(mappedBy = "venta", fetch = FetchType.LAZY)
    private Anulacion anulacion;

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

    /** Aplica una sola vez el descuento de afiliación sobre el subtotal de la venta. */
    public void aplicarDescuentoAfiliacion(TarjetaAfiliacion tarjeta) {
        if (tarjetaAfiliacion != null || descuento.signum() > 0) {
            throw new DatoInvalidoException("descuento", "Los descuentos no se acumulan.");
        }
        if (tarjeta == null || !tarjeta.isActiva()) {
            throw new DatoInvalidoException("numeroTarjeta", "La tarjeta de afiliación no está activa.");
        }
        tarjetaAfiliacion = tarjeta;
        descuento = subtotal.multiply(DESCUENTO_AFILIACION).setScale(2, RoundingMode.HALF_UP);
        total = subtotal.subtract(descuento);
    }

    /** Cambia únicamente el estado; los importes y detalles históricos permanecen intactos. */
    public void anular() {
        if (estado == Estado.ANULADA) {
            throw new VentaYaAnuladaException();
        }
        estado = Estado.ANULADA;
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

    public BigDecimal getDescuento() {
        return descuento;
    }

    public TarjetaAfiliacion getTarjetaAfiliacion() {
        return tarjetaAfiliacion;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Estado getEstado() {
        return estado;
    }

    public Usuario getCajero() {
        return cajero;
    }

    public Sucursal getSucursal() {
        return sucursal;
    }

    public List<DetalleVenta> getDetalles() {
        return List.copyOf(detalles);
    }

    public Anulacion getAnulacion() {
        return anulacion;
    }
}
