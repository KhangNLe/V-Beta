package app.VBeta.api.error;

/**
 * API failure for an authenticated caller who is not allowed to perform the action.
 */
public class ForbiddenException extends ApiException {
    /**
     * @param message client-safe authorization message
     */
    public ForbiddenException(String message) {
        super(ApiErrorCode.FORBIDDEN, message);
    }
}
