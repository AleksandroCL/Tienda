package com.proyecto.tienda.controller.api;

import com.proyecto.tienda.exception.CampoInvalidoException;
import com.proyecto.tienda.exception.CampoDuplicadoException;
import com.proyecto.tienda.exception.ConflictoException;
import com.proyecto.tienda.exception.RecursoNoEncontradoException;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice(basePackageClasses = JuegoRestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail formulario(MethodArgumentNotValidException e) {
        var campos = new LinkedHashMap<String, String>();
        e.getBindingResult().getFieldErrors().forEach(error -> campos.putIfAbsent(error.getField(), error.getDefaultMessage()));
        var problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Revisa los campos indicados.");
        problema.setProperty("campos", campos);
        return problema;
    }

    @ExceptionHandler(CampoInvalidoException.class)
    public ProblemDetail campo(CampoInvalidoException e) {
        var estado = e instanceof CampoDuplicadoException ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        var problema = ProblemDetail.forStatusAndDetail(estado, e.getMessage());
        problema.setProperty("campos", Map.of(e.getCampo(), e.getMessage()));
        return problema;
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail noEncontrado(RecursoNoEncontradoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ConflictoException.class)
    public ProblemDetail conflicto(ConflictoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integridad() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "El registro ya existe o tiene datos relacionados.");
    }

    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class, TypeMismatchException.class})
    public ProblemDetail datosInvalidos() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "La solicitud contiene datos inválidos.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail solicitud(Exception e) {
        if (e instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            return ProblemDetail.forStatusAndDetail(error.getStatusCode(), "La ruta, el método o los datos de la solicitud son inválidos.");
        }
        LOG.error("Error inesperado al procesar una solicitud de la API", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo completar la operación.");
    }
}
