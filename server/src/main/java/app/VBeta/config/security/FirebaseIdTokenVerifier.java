package app.VBeta.config.security;

import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

/**
 * Verifies Firebase ID tokens for request authentication.
 */
@FunctionalInterface
public interface FirebaseIdTokenVerifier {
    /**
     * Verifies a Firebase ID token.
     *
     * @param idToken bearer token value
     * @return decoded Firebase token
     * @throws FirebaseAuthException when the token is invalid or expired
     */
    FirebaseToken verifyIdToken(String idToken) throws FirebaseAuthException;
}
