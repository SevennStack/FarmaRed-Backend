package com.farmared.dominio.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.farmared.dominio.excepcion.DatoInvalidoException;

/** Tarjeta identificada y cuyo estado determina si puede obtener el descuento de afiliación. */
@Entity
@Table(name = "tarjeta_afiliacion", uniqueConstraints = @UniqueConstraint(
        name = "uq_tarjeta_afiliacion_numero", columnNames = "numero_tarjeta"))
public class TarjetaAfiliacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_tarjeta", nullable = false, length = 30)
    private String numeroTarjeta;

    @Column(nullable = false)
    private boolean activa = true;

    protected TarjetaAfiliacion() {
    }

    /** Registra una tarjeta nueva como activa después de normalizar espacios exteriores. */
    public TarjetaAfiliacion(String numeroTarjeta) {
        if (numeroTarjeta == null || numeroTarjeta.isBlank()) {
            throw new DatoInvalidoException("numeroTarjeta", "Escribe el número de tarjeta.");
        }
        String normalizado = numeroTarjeta.strip();
        if (normalizado.length() > 30) {
            throw new DatoInvalidoException("numeroTarjeta", "El número de tarjeta no puede superar 30 caracteres.");
        }
        this.numeroTarjeta = normalizado;
        this.activa = true;
    }

    /** Desactiva la tarjeta sin eliminar su historial de ventas. */
    public void desactivar() {
        activa = false;
    }

    public Long getId() {
        return id;
    }

    public String getNumeroTarjeta() {
        return numeroTarjeta;
    }

    public boolean isActiva() {
        return activa;
    }
}