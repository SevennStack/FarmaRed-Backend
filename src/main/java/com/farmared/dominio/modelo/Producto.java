package com.farmared.dominio.modelo;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.ProductoInactivoException;

@Entity
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String codigo;
    private String nombre;
    private String presentacion;
    private BigDecimal precio;
    private String categoria;
    private boolean requiereReceta;
    /** Aplica a cada sucursal (SUP-3). */
    private int existenciaMinima;
    private boolean activo;

    /** Lo necesita JPA. */
    protected Producto() {
    }

    public Producto(String codigo, String nombre, String presentacion, BigDecimal precio, String categoria,
            boolean requiereReceta, int existenciaMinima) {
        asignar(codigo, nombre, presentacion, precio, categoria, requiereReceta, existenciaMinima);
        this.activo = true;
    }

    /** El precio nuevo no afecta las ventas anteriores: cada detalle de venta guarda el suyo. */
    public void modificar(String codigo, String nombre, String presentacion, BigDecimal precio, String categoria,
            boolean requiereReceta, int existenciaMinima) {
        asignar(codigo, nombre, presentacion, precio, categoria, requiereReceta, existenciaMinima);
    }

    /** Baja lógica: el producto conserva sus lotes y ventas (RN-14). */
    public void darDeBaja() {
        activo = false;
    }

    /** Se usa antes de vender el producto o de registrarle un lote (RN-14). */
    public void exigirActivo() {
        if (!activo) {
            throw new ProductoInactivoException(nombre);
        }
    }

    /** Comprueba todo antes de cambiar algo, para conservar los datos anteriores si hay un error. */
    private void asignar(String codigo, String nombre, String presentacion, BigDecimal precio, String categoria,
            boolean requiereReceta, int existenciaMinima) {
        exigirTexto("codigo", codigo, "Escribe el código.");
        exigirTexto("nombre", nombre, "Escribe el nombre.");
        exigirTexto("presentacion", presentacion, "Escribe la presentación.");
        exigirTexto("categoria", categoria, "Escribe la categoría.");
        if (precio == null || precio.signum() <= 0) {
            throw new DatoInvalidoException("precio", "El precio debe ser mayor que cero.");
        }
        if (existenciaMinima < 0) {
            throw new DatoInvalidoException("existenciaMinima", "La existencia mínima debe ser de cero o más.");
        }
        this.codigo = codigo.strip();
        this.nombre = nombre.strip();
        this.presentacion = presentacion.strip();
        this.precio = precio;
        this.categoria = categoria.strip();
        this.requiereReceta = requiereReceta;
        this.existenciaMinima = existenciaMinima;
    }

    private static void exigirTexto(String campo, String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new DatoInvalidoException(campo, mensaje);
        }
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public String getPresentacion() {
        return presentacion;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public String getCategoria() {
        return categoria;
    }

    public boolean isRequiereReceta() {
        return requiereReceta;
    }

    public int getExistenciaMinima() {
        return existenciaMinima;
    }

    public boolean isActivo() {
        return activo;
    }
}
