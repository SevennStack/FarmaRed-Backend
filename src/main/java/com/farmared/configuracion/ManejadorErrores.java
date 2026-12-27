package com.farmared.configuracion;

import java.util.Map;
import java.util.TreeMap;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.farmared.dominio.excepcion.CredencialesInvalidasException;
import com.farmared.dominio.excepcion.DatoInvalidoException;
import com.farmared.dominio.excepcion.NoEncontradoException;
import com.farmared.dominio.excepcion.OperacionNoPermitidaException;
import com.farmared.dominio.excepcion.ReglaNegocioException;
import com.farmared.dominio.excepcion.SesionInvalidaException;
import com.farmared.dominio.excepcion.UsuarioInactivoException;
import com.farmared.servicio.dto.RespuestaError;

/** Convierte cada excepción en una respuesta HTTP con el mismo formato. */
@RestControllerAdvice
public class ManejadorErrores extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ManejadorErrores.class);

    /** Regla violada sin un manejador más específico. */
    @ExceptionHandler
    @ResponseStatus(HttpStatus.CONFLICT)
    RespuestaError reglaViolada(ReglaNegocioException error) {
        return respuesta(error);
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    RespuestaError credencialesInvalidas(CredencialesInvalidasException error) {
        return respuesta(error);
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    RespuestaError sesionInvalida(SesionInvalidaException error) {
        return respuesta(error);
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.FORBIDDEN)
    RespuestaError usuarioInactivo(UsuarioInactivoException error) {
        return respuesta(error);
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.FORBIDDEN)
    RespuestaError operacionNoPermitida(OperacionNoPermitidaException error) {
        return respuesta(error);
    }

    /** Spring la lanza cuando el rol no cumple el permiso del controlador. */
    @ExceptionHandler
    @ResponseStatus(HttpStatus.FORBIDDEN)
    RespuestaError rolSinPermiso(AccessDeniedException error, HttpServletRequest solicitud) {
        String mensaje = solicitud.getRequestURI().matches(".*/ventas/[0-9]+/anulacion")
                ? "Únicamente el gerente puede anular ventas."
                : "Tu rol no permite hacer esta operación.";
        return respuesta(new OperacionNoPermitidaException(mensaje));
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.NOT_FOUND)
    RespuestaError noEncontrado(NoEncontradoException error) {
        return respuesta(error);
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    RespuestaError datoInvalido(DatoInvalidoException error) {
        return new RespuestaError(error.getCodigo(), error.getMessage(), Map.of(error.getCampo(), error.getMessage()));
    }

    /** Dos solicitudes simultáneas pueden pasar la validación; la base de datos rechaza la segunda. */
    @ExceptionHandler
    @ResponseStatus(HttpStatus.CONFLICT)
    RespuestaError restriccionDeLaBase(DataIntegrityViolationException error) {
        LOG.warn("La base de datos rechazó la operación: {}", error.getMostSpecificCause().getMessage());
        return new RespuestaError("CONFLICTO", "Los datos chocan con otro registro. Revisa e inténtalo de nuevo.");
    }

    /** El detalle queda en el registro del servidor, no en la respuesta. */
    @ExceptionHandler
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    RespuestaError inesperado(Exception error) {
        LOG.error("Error inesperado", error);
        return new RespuestaError("ERROR_INTERNO", "Ocurrió un error inesperado. Inténtalo de nuevo.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
            HttpHeaders encabezados, HttpStatusCode estado, WebRequest solicitud) {
        Map<String, String> campos = new TreeMap<>();
        error.getBindingResult().getFieldErrors()
                .forEach(campo -> campos.putIfAbsent(campo.getField(), campo.getDefaultMessage()));
        return ResponseEntity.status(estado)
                .body(new RespuestaError("DATO_INVALIDO", "Revisa los campos marcados.", campos));
    }

    /** Errores propios de Spring: ruta que no existe, JSON mal escrito, método no permitido, etc. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception error, Object cuerpo,
            HttpHeaders encabezados, HttpStatusCode estado, WebRequest solicitud) {
        RespuestaError respuesta = estado.value() == HttpStatus.NOT_FOUND.value()
                ? new RespuestaError("NO_ENCONTRADO", "La ruta solicitada no existe.")
                : new RespuestaError("SOLICITUD_INVALIDA", "La solicitud no es válida.");
        return ResponseEntity.status(estado).headers(encabezados).body(respuesta);
    }

    private static RespuestaError respuesta(ReglaNegocioException error) {
        return new RespuestaError(error.getCodigo(), error.getMessage());
    }
}
