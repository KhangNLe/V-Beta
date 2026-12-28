package app.VBeta.api.error;

import org.springframework.http.HttpStatus;

/**
 * Base type for API failures that map onto the shared error envelope.
 */
public abstract class ApiException extends RuntimeException {
    private final ApiErrorCode code;

    /**
     * Creates an API exception with a stable error code and client-safe message.
     *
     * @param code mapped API error code
     * @param message client-safe error message
     */
    protected ApiException(ApiErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * @return stable API error code for this failure
     */
    public ApiErrorCode getCode() {
        return code;
    }

    /**
     * @return HTTP status paired with {@link #getCode()}
     */
    public HttpStatus getStatus() {
        return code.getStatus();
    }
}
