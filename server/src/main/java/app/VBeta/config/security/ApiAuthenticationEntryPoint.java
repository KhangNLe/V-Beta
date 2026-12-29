package app.VBeta.config.security;

import app.VBeta.api.error.ApiErrorCode;
import app.VBeta.config.ApiErrorResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Returns the shared {@code 401 UNAUTHORIZED} envelope when Spring Security rejects an unauthenticated request.
 */
@Component
public class ApiAuthenticationEntryPoint implements AuthenticationEntryPoint {
    private final ApiErrorResponseWriter errorResponseWriter;

    /**
     * @param errorResponseWriter writer for the shared JSON error envelope
     */
    public ApiAuthenticationEntryPoint(ApiErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    /**
     * Writes the unauthorized envelope for a request that reached a protected route without authentication.
     *
     * @param request current HTTP request
     * @param response HTTP response
     * @param authException security authentication failure
     * @throws IOException when the response body cannot be written
     */
    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        errorResponseWriter.write(
                request,
                response,
                ApiErrorCode.UNAUTHORIZED,
                ApiErrorCode.UNAUTHORIZED.getDefaultMessage()
        );
    }
}
