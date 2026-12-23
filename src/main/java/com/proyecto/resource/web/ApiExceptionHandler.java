package com.proyecto.resource.web;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.proyecto.resource.identity.ForbiddenException;
import com.proyecto.resource.identity.UnauthorizedException;
import com.proyecto.resource.service.SpaceNameAlreadyExistsException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Errores como application/problem+json. Los mensajes van en español y nunca repiten el valor rechazado;
 * los de validación llevan el detalle por campo en {@code errors}.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final int MAX_FIELD_NAME = 100;

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField).thenComparing(FieldError::getDefaultMessage))
                .forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));
        return invalid(ex, errors, headers, status, request);
    }

    /** Parámetros de la URL con restricciones (@Min, @Max): {@code size=51}, {@code page=-1}. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getAllValidationResults().forEach(result -> result.getResolvableErrors()
                .forEach(error -> errors.putIfAbsent(result.getMethodParameter().getParameterName(), error.getDefaultMessage())));
        return invalid(ex, errors, headers, status, request);
    }

    /** Un parámetro de la URL con un valor del tipo equivocado: {@code size=abc}, {@code type=NO_EXISTE}. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String name = ex instanceof MethodArgumentTypeMismatchException mismatch ? mismatch.getName() : ex.getPropertyName();
        Class<?> required = ex.getRequiredType();
        return invalid(ex, Map.of(name == null ? "parametro" : name, describe(required)), headers, status, request);
    }

    /** JSON roto, o un campo con tipo o valor imposible (decimal en un entero, tipo desconocido): sin eco del valor. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (ex.getCause() instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()) {
            Class<?> target = mapping instanceof MismatchedInputException mismatch ? mismatch.getTargetType() : null;
            return invalid(ex, Map.of(path(mapping), describe(target)), headers, status, request);
        }
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Cuerpo inválido",
                "El cuerpo de la petición falta o no es un JSON válido");
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(UnauthorizedException.class)
    ProblemDetail unauthorized(UnauthorizedException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "No autenticado", ex.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail forbidden(ForbiddenException ex) {
        return problem(HttpStatus.FORBIDDEN, "Sin permiso", ex.getMessage());
    }

    @ExceptionHandler(SpaceNameAlreadyExistsException.class)
    ProblemDetail nameAlreadyExists(SpaceNameAlreadyExistsException ex) {
        return problem(HttpStatus.CONFLICT, "Nombre ya registrado", ex.getMessage());
    }

    /** MongoDB caído o sin respuesta: el cliente puede reintentar. */
    @ExceptionHandler({DataAccessResourceFailureException.class, QueryTimeoutException.class})
    ProblemDetail databaseUnavailable(Exception ex) {
        log.error("Base de datos no disponible", ex);
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Servicio no disponible",
                "La base de datos no responde; intente de nuevo en unos instantes");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Error no controlado", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno", "Ocurrió un error inesperado");
    }

    private ResponseEntity<Object> invalid(Exception ex, Map<String, String> errors, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Datos inválidos", "Hay campos inválidos");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }

    /** Ruta del campo dentro del JSON, por ejemplo {@code schedule.MONDAY[0].open}; acotada por si la clave es enorme. */
    private static String path(JsonMappingException mapping) {
        StringBuilder path = new StringBuilder();
        for (JsonMappingException.Reference ref : mapping.getPath()) {
            if (ref.getFieldName() != null) {
                path.append(path.isEmpty() ? "" : ".").append(ref.getFieldName());
            } else {
                path.append('[').append(ref.getIndex()).append(']');
            }
        }
        return path.length() > MAX_FIELD_NAME ? path.substring(0, MAX_FIELD_NAME) + "…" : path.toString();
    }

    /** Qué se esperaba en un campo cuyo valor no pudo convertirse; nunca repite lo recibido. */
    private static String describe(Class<?> expected) {
        if (expected == null) {
            return "tiene un formato no válido";
        }
        if (expected.isEnum()) {
            return "debe ser uno de: " + Arrays.stream(expected.getEnumConstants()).map(Object::toString)
                    .collect(Collectors.joining(", "));
        }
        if (Integer.class.equals(expected) || Long.class.equals(expected) || int.class.equals(expected)
                || long.class.equals(expected)) {
            return "debe ser un número entero";
        }
        return String.class.equals(expected) ? "debe ser un texto" : "tiene un formato no válido";
    }
}
