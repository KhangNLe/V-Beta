package app.VBeta.api.error;

/**
 * API failure for a missing domain resource.
 */
public class NotFoundException extends ApiException {
    /**
     * @param message client-safe not-found message
     */
    public NotFoundException(String message) {
        super(ApiErrorCode.NOT_FOUND, message);
    }
}
