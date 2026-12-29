package app.VBeta.config.security;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Production Firebase ID token verifier backed by the Firebase Admin SDK.
 */
@Component
@Profile("!test")
public class FirebaseSdkIdTokenVerifier implements FirebaseIdTokenVerifier {
    /**
     * {@inheritDoc}
     */
    @Override
    public FirebaseToken verifyIdToken(String idToken) throws FirebaseAuthException {
        return FirebaseAuth.getInstance().verifyIdToken(idToken);
    }
}
