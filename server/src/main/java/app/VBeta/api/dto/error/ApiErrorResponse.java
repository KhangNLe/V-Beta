package app.VBeta.api.dto.error;

import app.VBeta.api.error.ApiErrorCode;

import java.time.Instant;

/**
 * Standard JSON error envelope returned by API failure paths.
 *
 * @param code stable machine-readable error code
 * @param message client-safe error message
 * @param status numeric HTTP status matching the response
 * @param path request URI without the query string
 * @param timestamp UTC time when the error was produced
 */
public record ApiErrorResponse(
        String code,
        String message,
        int status,
        String path,
        Instant timestamp
) {
    /**
     * Builds an error envelope for the given code, message, and request path.
     *
     * @param errorCode mapped API error code
     * @param message client-safe error message
     * @param path request URI without the query string
     * @return populated error envelope with the current UTC timestamp
     */
    public static ApiErrorResponse of(ApiErrorCode errorCode, String message, String path) {
        return new ApiErrorResponse(
                errorCode.name(),
                message,
                errorCode.getStatus().value(),
                path,
                Instant.now()
        );
    }
}
