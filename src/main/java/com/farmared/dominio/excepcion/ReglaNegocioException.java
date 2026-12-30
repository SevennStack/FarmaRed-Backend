package com.farmared.dominio.excepcion;

/**
 * Base de las excepciones del negocio. El código identifica el error para el frontend
 * y el mensaje se muestra al usuario.
 */
public abstract class ReglaNegocioException extends RuntimeException {

    private final String codigo;

    protected ReglaNegocioException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
