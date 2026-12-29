package app.VBeta.config;

import app.VBeta.config.security.FirebaseIdTokenVerifier;
import com.google.firebase.ErrorCode;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Test-profile token verifier that rejects every bearer token.
 * Full-context tests do not initialize the Firebase Admin SDK.
 */
@Component
@Profile("test")
public class TestFirebaseIdTokenVerifier implements FirebaseIdTokenVerifier {
    /**
     * {@inheritDoc}
     */
    @Override
    public FirebaseToken verifyIdToken(String idToken) throws FirebaseAuthException {
        throw new FirebaseAuthException(
                ErrorCode.UNAUTHENTICATED,
                "Invalid or expired Firebase token",
                null,
                null,
                AuthErrorCode.INVALID_ID_TOKEN
        );
    }
}
