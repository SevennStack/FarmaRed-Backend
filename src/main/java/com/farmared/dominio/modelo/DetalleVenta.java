package com.farmared.dominio.modelo;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class DetalleVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Venta venta;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Producto producto;
    private int cantidad;
    private BigDecimal precioUnitario;

    @ElementCollection
    @CollectionTable(name = "detalle_venta_lote", joinColumns = @JoinColumn(name = "detalle_venta_id"))
    private Set<SalidaLote> salidas = new LinkedHashSet<>();

    protected DetalleVenta() {
    }

    DetalleVenta(Venta venta, Producto producto, int cantidad, List<Lote> lotes) {
        this.venta = venta;
        this.producto = producto;
        this.cantidad = cantidad;
        this.precioUnitario = producto.getPrecio();

        int restante = cantidad;
        for (Lote lote : lotes) {
            int salida = Math.min(restante, lote.getCantidad());
            lote.descontar(salida);
            salidas.add(new SalidaLote(lote.getId(), salida));
            restante -= salida;
            if (restante == 0) {
                break;
            }
        }
    }

    @Embeddable
    public record SalidaLote(Long loteId, int cantidad) {
    }

    public Long getProductoId() {
        return producto.getId();
    }

    public int getCantidad() {
        return cantidad;
    }

    /** Devuelve una copia inmutable de las cantidades históricas, sin exponer la colección JPA. */
    public Set<SalidaLote> getSalidas() {
        return Set.copyOf(salidas);
    }
}
