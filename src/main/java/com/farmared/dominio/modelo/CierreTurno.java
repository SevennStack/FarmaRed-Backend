package com.farmared.dominio.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import com.farmared.dominio.excepcion.DatoInvalidoException;

@Entity
public class CierreTurno {

    private static final BigDecimal IMPORTE_MAXIMO = new BigDecimal("99999999.99");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "efectivo_declarado", nullable = false, precision = 10, scale = 2)
    private BigDecimal efectivoDeclarado;

    @Column(name = "total_vendido", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalVendido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cajero_id", nullable = false)
    private Usuario cajero;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    protected CierreTurno() {
    }

    public CierreTurno(LocalDate fecha, BigDecimal efectivoDeclarado, BigDecimal totalVendido,
            Usuario cajero, Sucursal sucursal) {
        if (fecha == null) {
            throw new DatoInvalidoException("fecha", "La fecha del cierre es obligatoria.");
        }
        validarImporte(efectivoDeclarado, "efectivoDeclarado", "El efectivo declarado");
        validarImporte(totalVendido, "totalVendido", "El total vendido");
        if (cajero == null || sucursal == null) {
            throw new DatoInvalidoException("cajero", "El cajero y la sucursal son obligatorios.");
        }
        this.fecha = fecha;
        this.efectivoDeclarado = efectivoDeclarado;
        this.totalVendido = totalVendido;
        this.cajero = cajero;
        this.sucursal = sucursal;
    }

    private static void validarImporte(BigDecimal importe, String campo, String nombre) {
        if (importe == null || importe.signum() < 0 || importe.scale() > 2
                || importe.compareTo(IMPORTE_MAXIMO) > 0) {
            throw new DatoInvalidoException(campo,
                    nombre + " debe ser mayor o igual a cero, tener máximo dos decimales y no superar Q99,999,999.99.");
        }
    }

    public BigDecimal diferencia() {
        return efectivoDeclarado.subtract(totalVendido);
    }

    public ResultadoCierre resultado() {
        int comparacion = diferencia().compareTo(BigDecimal.ZERO);
        if (comparacion == 0) {
            return ResultadoCierre.CUADRADA;
        }
        return comparacion < 0 ? ResultadoCierre.FALTANTE : ResultadoCierre.SOBRANTE;
    }

    public boolean estaCuadrada() {
        return resultado() == ResultadoCierre.CUADRADA;
    }

    public boolean tieneFaltante() {
        return resultado() == ResultadoCierre.FALTANTE;
    }

    public boolean tieneSobrante() {
        return resultado() == ResultadoCierre.SOBRANTE;
    }

    public Long getId() { return id; }
    public LocalDate getFecha() { return fecha; }
    public BigDecimal getEfectivoDeclarado() { return efectivoDeclarado; }
    public BigDecimal getTotalVendido() { return totalVendido; }
    public Usuario getCajero() { return cajero; }
    public Sucursal getSucursal() { return sucursal; }
}
