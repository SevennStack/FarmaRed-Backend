package com.farmared.dominio.excepcion;

/** No dice cuál de los dos datos falló, para no revelar qué usuarios existen. */
public class CredencialesInvalidasException extends ReglaNegocioException {

    public CredencialesInvalidasException() {
        super("CREDENCIALES_INVALIDAS", "El usuario o la contraseña no son válidos.");
    }
}
