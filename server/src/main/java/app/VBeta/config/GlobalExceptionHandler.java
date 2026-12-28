package app.VBeta.config;

import app.VBeta.api.dto.error.ApiErrorResponse;
import app.VBeta.api.error.ApiErrorCode;
import app.VBeta.api.error.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.util.stream.Collectors;

/**
 * {@code GlobalExceptionHandler} maps API and Spring MVC failures onto the shared JSON error envelope.
 * <p>
 * Controllers that still catch exceptions locally keep their current status mapping until later
 * sprint phases. Failures that reach this advice, including bean validation and uncaught exceptions,
 * already return {@link ApiErrorResponse}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Maps typed API exceptions onto the shared envelope.
     *
     * @param ex typed API failure
     * @param request current HTTP request
     * @return error envelope with the exception status
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
        return build(ex.getCode(), ex.getMessage(), request);
    }

    /**
     * Maps illegal-argument failures to {@code 400 VALIDATION_ERROR}.
     *
     * @param ex illegal argument failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request
    ) {
        return build(ApiErrorCode.VALIDATION_ERROR, ex.getMessage(), request);
    }

    /**
     * Maps bean-validation failures on request bodies or model attributes.
     *
     * @param ex method argument validation failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("; "));
        return build(ApiErrorCode.VALIDATION_ERROR, message, request);
    }

    /**
     * Maps method-parameter constraint violations.
     *
     * @param ex constraint violation failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request
    ) {
        String message = ex.getConstraintViolations().stream()
                .map(this::formatConstraintViolation)
                .collect(Collectors.joining("; "));
        return build(ApiErrorCode.VALIDATION_ERROR, message, request);
    }

    /**
     * Maps Spring Framework 6 method validation failures.
     *
     * @param ex handler method validation failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleHandlerMethodValidation(
            HandlerMethodValidationException ex,
            HttpServletRequest request
    ) {
        String message = ex.getAllErrors().stream()
                .map(error -> error.getDefaultMessage() == null ? "Invalid request" : error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return build(ApiErrorCode.VALIDATION_ERROR, message, request);
    }

    /**
     * Maps query or path values that cannot be converted to the target type.
     *
     * @param ex type mismatch failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request
    ) {
        String message = "Invalid value for parameter " + ex.getName();
        return build(ApiErrorCode.VALIDATION_ERROR, message, request);
    }

    /**
     * Maps missing required request parameters.
     *
     * @param ex missing parameter failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex,
            HttpServletRequest request
    ) {
        String message = "Missing required parameter " + ex.getParameterName();
        return build(ApiErrorCode.VALIDATION_ERROR, message, request);
    }

    /**
     * Maps unreadable or malformed request bodies.
     *
     * @param ex unreadable body failure
     * @param request current HTTP request
     * @return validation error envelope
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {
        return build(ApiErrorCode.VALIDATION_ERROR, "Malformed request body", request);
    }

    /**
     * Maps legacy {@link ResponseStatusException} failures onto the shared envelope.
     *
     * @param ex response status failure
     * @param request current HTTP request
     * @return error envelope using the exception status
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatus(
            ResponseStatusException ex,
            HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        ApiErrorCode code = ApiErrorCode.fromStatus(status);
        String message = code == ApiErrorCode.INTERNAL_ERROR ? code.getDefaultMessage() : ex.getReason();
        return build(code, message, request);
    }

    /**
     * Maps any remaining failure to a generic {@code 500 INTERNAL_ERROR} envelope.
     *
     * @param ex unhandled failure
     * @param request current HTTP request
     * @return generic internal error envelope
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnhandled(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        return build(ApiErrorCode.INTERNAL_ERROR, ApiErrorCode.INTERNAL_ERROR.getDefaultMessage(), request);
    }

    private ResponseEntity<ApiErrorResponse> build(ApiErrorCode code, String message, HttpServletRequest request) {
        String safeMessage = code == ApiErrorCode.INTERNAL_ERROR
                ? ApiErrorCode.INTERNAL_ERROR.getDefaultMessage()
                : firstNonBlank(message, code.getDefaultMessage());
        ApiErrorResponse body = ApiErrorResponse.of(code, safeMessage, request.getRequestURI());
        return ResponseEntity.status(code.getStatus())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }

    private String formatFieldError(FieldError error) {
        String defaultMessage = error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage();
        return error.getField() + ": " + defaultMessage;
    }

    private String formatConstraintViolation(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath() == null ? "" : violation.getPropertyPath().toString();
        String detail = violation.getMessage() == null ? "is invalid" : violation.getMessage();
        if (path.isBlank()) {
            return detail;
        }
        int lastDot = path.lastIndexOf('.');
        String field = lastDot >= 0 ? path.substring(lastDot + 1) : path;
        return field + ": " + detail;
    }

    private String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
