package app.VBeta.config;

import app.VBeta.api.dto.error.ApiErrorResponse;
import app.VBeta.api.error.ApiErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Writes the shared API error envelope from non-MVC paths such as security filters.
 */
@Component
public class ApiErrorResponseWriter {
    private final ObjectMapper objectMapper;

    /**
     * @param objectMapper JSON mapper used to serialize the error envelope
     */
    public ApiErrorResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Writes a JSON error envelope and completes the response.
     *
     * @param request current HTTP request
     * @param response HTTP response to write
     * @param code mapped API error code
     * @param message client-safe error message
     * @throws IOException when the response body cannot be written
     */
    public void write(
            HttpServletRequest request,
            HttpServletResponse response,
            ApiErrorCode code,
            String message
    ) throws IOException {
        String safeMessage = code == ApiErrorCode.INTERNAL_ERROR
                ? ApiErrorCode.INTERNAL_ERROR.getDefaultMessage()
                : firstNonBlank(message, code.getDefaultMessage());
        ApiErrorResponse body = ApiErrorResponse.of(code, safeMessage, request.getRequestURI());

        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), body);
    }

    private String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
