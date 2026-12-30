package com.farmared.dominio.modelo;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.EstadoTrasladoInvalidoException;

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

    /** Vacío hasta que el traslado se recibe (RN-18). */
    @ElementCollection
    @CollectionTable(name = "traslado_lote", joinColumns = @JoinColumn(name = "traslado_id"))
    private Set<LoteMovido> lotesMovidos = new LinkedHashSet<>();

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

    /** Antes hay que comprobar la existencia del origen (RN-6). Aprobar no mueve existencias. */
    public void aprobar() {
        exigirSolicitado();
        estado = EstadoTraslado.APROBADO;
    }

    /** Solo se puede enviar un traslado que ya fue aprobado (RN-5, SUP-9). */
    public void enviar() {
        if (estado != EstadoTraslado.APROBADO) {
            throw new EstadoTrasladoInvalidoException("Solo se puede enviar un traslado aprobado. Este traslado está " + estado.name().toLowerCase(Locale.ROOT) + ".");
        }
        estado = EstadoTraslado.ENVIADO;
    }

    /** El servicio mueve las existencias en la misma transacción (RN-18). */
    public void recibir(Set<LoteMovido> movidos) {
        exigirEnviado();
        if (movidos.stream().mapToInt(LoteMovido::cantidad).sum() != cantidad) {
            throw new DatoInvalidoException("cantidad", "Los lotes movidos deben sumar la cantidad del traslado.");
        }
        lotesMovidos.addAll(movidos);
        estado = EstadoTraslado.RECIBIDO;
    }

    /** Solo se recibe un traslado enviado (RN-5, SUP-9). */
    public void exigirEnviado() {
        if (estado == EstadoTraslado.SOLICITADO || estado == EstadoTraslado.APROBADO) {
            throw new EstadoTrasladoInvalidoException("El traslado aún no ha sido enviado. Este traslado está "
                    + estado.name().toLowerCase(Locale.ROOT) + ".");
        }
        if (estado != EstadoTraslado.ENVIADO) {
            throw new EstadoTrasladoInvalidoException("Solo se puede recibir un traslado enviado."
                    + " Este traslado está " + estado.name().toLowerCase(Locale.ROOT) + ".");
        }
    }

    /** Un traslado rechazado ya no cambia de estado. */
    public void rechazar(String motivo) {
        exigirSolicitado();
        if (motivo == null || motivo.isBlank()) {
            throw new DatoInvalidoException("motivo", "Escribe el motivo del rechazo.");
        }
        motivoRechazo = motivo.strip();
        estado = EstadoTraslado.RECHAZADO;
    }

    /** Solo se aprueba o rechaza un traslado solicitado (RN-5, SUP-9). */
    public void exigirSolicitado() {
        if (estado != EstadoTraslado.SOLICITADO) {
            throw new EstadoTrasladoInvalidoException("Solo se puede aprobar o rechazar un traslado solicitado."
                    + " Este traslado está " + estado.name().toLowerCase(Locale.ROOT) + ".");
        }
    }

    /** Unidades que salieron de un lote del origen y el lote del destino donde quedaron. */
    @Embeddable
    public record LoteMovido(Long loteOrigenId, Long loteDestinoId, int cantidad) {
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

    public Set<LoteMovido> getLotesMovidos() {
        return Set.copyOf(lotesMovidos);
    }
}
