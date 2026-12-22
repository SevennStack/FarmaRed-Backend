package com.farmared.dominio.excepcion;

/** Un dato no cumple una regla del negocio. Indica cuál es el campo. */
public class DatoInvalidoException extends ReglaNegocioException {

    private final String campo;

    public DatoInvalidoException(String campo, String mensaje) {
        super("DATO_INVALIDO", mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
