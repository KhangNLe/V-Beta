package app.VBeta.config.security;

import app.VBeta.api.error.ApiErrorCode;
import app.VBeta.config.ApiErrorResponseWriter;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * {@code FirebaseAuthFilter} validates Firebase bearer tokens and populates Spring Security context.
 * <p>
 * When a valid token is provided, the authenticated principal is set to the Firebase UID and token
 * claims are attached as authentication details. Invalid or expired tokens return the shared
 * {@code 401 UNAUTHORIZED} JSON envelope.
 */
public class FirebaseAuthFilter extends OncePerRequestFilter {
    private final ApiErrorResponseWriter errorResponseWriter;
    private final FirebaseIdTokenVerifier tokenVerifier;

    /**
     * @param errorResponseWriter writer for the shared JSON error envelope
     * @param tokenVerifier Firebase ID token verifier
     */
    public FirebaseAuthFilter(
            ApiErrorResponseWriter errorResponseWriter,
            FirebaseIdTokenVerifier tokenVerifier
    ) {
        this.errorResponseWriter = errorResponseWriter;
        this.tokenVerifier = tokenVerifier;
    }

    /**
     * Processes each request for optional Firebase bearer authentication.
     *
     * @param request incoming HTTP request
     * @param response HTTP response
     * @param filterChain downstream filter chain
     * @throws ServletException when servlet-level filtering fails
     * @throws IOException when IO fails while writing unauthorized response
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String idToken = authHeader.substring(7);
        try {
            FirebaseToken decodedToken = tokenVerifier.verifyIdToken(idToken);
            String uid = decodedToken.getUid();

            var auth = new UsernamePasswordAuthenticationToken(
                    uid,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_USER")));
            auth.setDetails(decodedToken.getClaims());
            SecurityContextHolder.getContext().setAuthentication(auth);

        } catch (FirebaseAuthException e) {
            errorResponseWriter.write(
                    request,
                    response,
                    ApiErrorCode.UNAUTHORIZED,
                    "Invalid or expired Firebase token"
            );
            return;
        }

        filterChain.doFilter(request, response);
    }
}
