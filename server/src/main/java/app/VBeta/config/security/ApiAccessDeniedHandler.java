package app.VBeta.config.security;

import app.VBeta.api.error.ApiErrorCode;
import app.VBeta.config.ApiErrorResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Returns the shared {@code 403 FORBIDDEN} envelope when Spring Security denies an authenticated request.
 */
@Component
public class ApiAccessDeniedHandler implements AccessDeniedHandler {
    private final ApiErrorResponseWriter errorResponseWriter;

    /**
     * @param errorResponseWriter writer for the shared JSON error envelope
     */
    public ApiAccessDeniedHandler(ApiErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    /**
     * Writes the forbidden envelope for an authenticated request that Spring Security rejects.
     *
     * @param request current HTTP request
     * @param response HTTP response
     * @param accessDeniedException security access failure
     * @throws IOException when the response body cannot be written
     */
    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {
        errorResponseWriter.write(
                request,
                response,
                ApiErrorCode.FORBIDDEN,
                ApiErrorCode.FORBIDDEN.getDefaultMessage()
        );
    }
}
