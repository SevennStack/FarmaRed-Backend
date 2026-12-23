package com.farmared.dominio.excepcion;

/** Un usuario desactivado intentó iniciar sesión. */
public class UsuarioInactivoException extends ReglaNegocioException {

    public UsuarioInactivoException() {
        super("USUARIO_INACTIVO", "Tu usuario está inactivo. Consulta con el administrador general.");
    }
}
