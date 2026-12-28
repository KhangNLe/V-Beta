package app.VBeta.api.error;

/**
 * API failure for invalid input or business-rule validation.
 */
public class BadRequestException extends ApiException {
    /**
     * @param message client-safe validation message
     */
    public BadRequestException(String message) {
        super(ApiErrorCode.VALIDATION_ERROR, message);
    }
}
