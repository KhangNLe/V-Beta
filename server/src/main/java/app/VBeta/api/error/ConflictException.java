package app.VBeta.api.error;

/**
 * API failure for a duplicate or otherwise conflicting request.
 */
public class ConflictException extends ApiException {
    /**
     * @param message client-safe conflict message
     */
    public ConflictException(String message) {
        super(ApiErrorCode.CONFLICT, message);
    }
}
