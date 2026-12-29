package app.VBeta.config;

import app.VBeta.config.security.ApiAccessDeniedHandler;
import app.VBeta.config.security.ApiAuthenticationEntryPoint;
import app.VBeta.config.security.FirebaseAuthFilter;
import app.VBeta.config.security.FirebaseIdTokenVerifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * {@code SecurityConfig} defines HTTP security policy for the API.
 * <p>
 * It configures stateless token-based authentication, enables CORS integration,
 * and inserts the {@link FirebaseAuthFilter} into Spring Security's filter chain.
 * Unauthenticated and access-denied security failures return the shared JSON error envelope.
 */
@Configuration
public class SecurityConfig {

    /**
     * Creates the Firebase authentication filter used by the security chain.
     *
     * @param errorResponseWriter writer for invalid-token 401 envelopes
     * @param tokenVerifier Firebase ID token verifier
     * @return Firebase authentication filter
     */
    @Bean
    FirebaseAuthFilter firebaseAuthFilter(
            ApiErrorResponseWriter errorResponseWriter,
            FirebaseIdTokenVerifier tokenVerifier
    ) {
        return new FirebaseAuthFilter(errorResponseWriter, tokenVerifier);
    }

    /**
     * Builds the primary {@link SecurityFilterChain} for API requests.
     * <p>
     * This chain disables CSRF for stateless API usage, permits selected public endpoints,
     * and requires authentication for all other routes.
     *
     * @param http Spring Security HTTP builder
     * @param firebaseAuthFilter Firebase token authentication filter
     * @param authenticationEntryPoint writer for missing-authentication 401 responses
     * @param accessDeniedHandler writer for Spring Security 403 responses
     * @return configured security filter chain
     * @throws Exception when the security chain cannot be built
     */
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            FirebaseAuthFilter firebaseAuthFilter,
            ApiAuthenticationEntryPoint authenticationEntryPoint,
            ApiAccessDeniedHandler accessDeniedHandler
    ) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS)) // We want to be stateless since we're using Firebase token auth, so we don't need HTTP sessions at all
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/health").permitAll() // Allow unauthenticated access to the health endpoint for monitoring tools like Heroku and uptime robots to check if the server is running
                        .requestMatchers("/api/v1/meta").permitAll()
                        // guest or public read only browsing
                        .requestMatchers("/api/home/wall-sections").permitAll()
                        .requestMatchers("/api/home/wall-sections/*/problems").permitAll()
                        .requestMatchers("/api/home/wall-sections/*/problems/*").permitAll()
                        .requestMatchers("/api/search/**").permitAll()

                        // Everything else requires authentication
                        .anyRequest().authenticated())
                .addFilterBefore(firebaseAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
