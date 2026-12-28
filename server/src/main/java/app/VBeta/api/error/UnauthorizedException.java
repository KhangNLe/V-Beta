package app.VBeta.api.error;

/**
 * API failure for missing or invalid authentication.
 */
public class UnauthorizedException extends ApiException {
    /**
     * @param message client-safe authentication message
     */
    public UnauthorizedException(String message) {
        super(ApiErrorCode.UNAUTHORIZED, message);
    }
}
