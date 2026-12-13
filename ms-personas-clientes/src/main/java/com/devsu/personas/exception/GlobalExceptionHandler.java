package com.devsu.personas.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Traduce las excepciones de la aplicación y de Spring MVC a respuestas HTTP
 * con un cuerpo JSON uniforme: {@code timestamp}, {@code status}, {@code error}
 * y, en errores de validación, {@code details}.
 *
 * <p>Los errores del cliente (datos inválidos, rutas o métodos incorrectos)
 * responden 4xx. Solo los errores no previstos responden 500.</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * El recurso solicitado no existe, por ejemplo un {@code clienteId} desconocido.
     *
     * @param ex excepción con el detalle del recurso buscado
     * @return respuesta 404
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleResourceNotFound(ResourceNotFoundException ex) {
        log.warn("Recurso no encontrado: {}", ex.getMessage());
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * Una regla de negocio impide la operación, por ejemplo una identificación duplicada.
     *
     * @param ex excepción con el motivo del rechazo
     * @return respuesta 400
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, Object>> handleBusinessException(BusinessException ex) {
        log.warn("Error de negocio: {}", ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /**
     * El cuerpo de la solicitud no cumple las validaciones del DTO ({@code @Valid}).
     *
     * @param ex excepción con los campos inválidos
     * @return respuesta 400 con el detalle de cada campo
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationErrors(MethodArgumentNotValidException ex) {
        Map<String, String> errores = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errores.put(error.getField(), error.getDefaultMessage()));
        return buildValidationResponse(errores);
    }

    /**
     * Una entidad no cumple sus validaciones al guardarse, por ejemplo un
     * {@code PATCH} que deja el nombre vacío.
     *
     * @param ex excepción con las restricciones incumplidas
     * @return respuesta 400 con el detalle de cada campo
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> errores = new HashMap<>();
        ex.getConstraintViolations()
                .forEach(v -> errores.put(v.getPropertyPath().toString(), v.getMessage()));
        return buildValidationResponse(errores);
    }

    /**
     * Falló el commit de una transacción. Si la causa es una validación de la
     * entidad, se responde como error de validación. En otro caso es un error interno.
     *
     * @param ex excepción de la transacción
     * @return respuesta 400 si fue una validación, 500 en otro caso
     */
    @ExceptionHandler(TransactionSystemException.class)
    public ResponseEntity<Map<String, Object>> handleTransactionSystem(TransactionSystemException ex) {
        if (ex.getRootCause() instanceof ConstraintViolationException violacion) {
            return handleConstraintViolation(violacion);
        }
        return handleGenericException(ex);
    }

    /**
     * El cuerpo no es un JSON válido o un campo tiene un tipo incorrecto.
     *
     * @param ex excepción de lectura del cuerpo
     * @return respuesta 400
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("Cuerpo de la solicitud inválido: {}", ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST,
                "El cuerpo de la solicitud no es válido. Revise el formato JSON y los tipos de datos.");
    }

    /**
     * Un parámetro de la ruta o de la consulta tiene un formato inválido,
     * por ejemplo un UUID mal escrito.
     *
     * @param ex excepción con el nombre y el valor del parámetro
     * @return respuesta 400
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.warn("Parámetro con formato inválido: {}={}", ex.getName(), ex.getValue());
        return buildResponse(HttpStatus.BAD_REQUEST,
                "El parámetro '" + ex.getName() + "' tiene un formato inválido: '" + ex.getValue() + "'.");
    }

    /**
     * Falta un parámetro obligatorio de la consulta.
     *
     * @param ex excepción con el nombre del parámetro
     * @return respuesta 400
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> handleMissingParameter(MissingServletRequestParameterException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST,
                "Falta el parámetro obligatorio '" + ex.getParameterName() + "'.");
    }

    /**
     * La ruta solicitada no existe.
     *
     * @param ex excepción con la ruta
     * @return respuesta 404
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNoResource(NoResourceFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, "La ruta '/" + ex.getResourcePath() + "' no existe.");
    }

    /**
     * El método HTTP no está permitido en esa ruta.
     *
     * @param ex excepción con el método recibido
     * @return respuesta 405
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return buildResponse(HttpStatus.METHOD_NOT_ALLOWED,
                "El método " + ex.getMethod() + " no está permitido en esta ruta.");
    }

    /**
     * El {@code Content-Type} de la solicitud no es JSON.
     *
     * @param ex excepción con el tipo recibido
     * @return respuesta 415
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleMediaType(HttpMediaTypeNotSupportedException ex) {
        return buildResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Content-Type no soportado. Use application/json.");
    }

    /**
     * Cualquier error no previsto. El detalle queda en el log y no se expone al cliente.
     *
     * @param ex excepción original
     * @return respuesta 500
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        log.error("Error inesperado: {}", ex.getMessage(), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");
    }

    /** Arma el cuerpo estándar de error. */
    private ResponseEntity<Map<String, Object>> buildResponse(HttpStatus status, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", status.value());
        body.put("error", message);
        return new ResponseEntity<>(body, status);
    }

    /** Arma el cuerpo de error de validación con el detalle por campo. */
    private ResponseEntity<Map<String, Object>> buildValidationResponse(Map<String, String> errores) {
        ResponseEntity<Map<String, Object>> respuesta = buildResponse(HttpStatus.BAD_REQUEST, "Validación fallida");
        respuesta.getBody().put("details", errores);
        return respuesta;
    }
}
