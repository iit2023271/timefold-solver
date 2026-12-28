package ai.timefold.solver.service.maps.service.client.impl.error;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;

import ai.timefold.solver.service.definition.api.dto.error.ErrorInfo;
import ai.timefold.solver.service.definition.internal.error.ErrorCodes;
import ai.timefold.solver.service.definition.internal.error.TimefoldRuntimeException;

import org.eclipse.microprofile.rest.client.ext.ResponseExceptionMapper;

import io.smallrye.common.annotation.Blocking;

@Blocking
public class MapServiceExceptionMapper implements ResponseExceptionMapper<Exception> {

    static final int TOO_MANY_REQUESTS = 429;

    @Override
    public Exception toThrowable(Response response) {
        String message = null;
        String code = null;

        if (response.hasEntity()) {
            try {
                ErrorInfo errorMessage = response.readEntity(ErrorInfo.class);
                message = errorMessage.getMessage();
                code = errorMessage.getCode();
            } catch (Exception e) {
                try {
                    message = response.readEntity(String.class);
                } catch (Exception ignored) {
                    // The entity could not be read; fall through to the default message below.
                }
            }
        }

        if (message == null || message.isEmpty()) {
            message = "Client error on Maps Service, status code: " + response.getStatus();
        }

        if (response.getStatus() == Response.Status.GONE.getStatusCode()) {
            code = ErrorCodes.MAP_SERVICE_CLIENT_REQUEST_ERROR;
            return new GoneRuntimeException(code, message, false);
        }

        if (code == null || code.isEmpty()) {
            code = ErrorCodes.MAP_SERVICE_CLIENT_REQUEST_ERROR;
        }

        if (response.getStatus() == TOO_MANY_REQUESTS) {
            // A 429 is a transient rate-limit refusal, not a bad request: map it to a dedicated,
            // recoverable exception so that @Retry callers retry it instead of aborting on it.
            return new MapServiceTooManyRequestsException(code, message, true,
                    parseRetryAfter(response.getHeaderString(HttpHeaders.RETRY_AFTER)));
        }

        if (response.getStatus() >= 400 && response.getStatus() < 500) {
            return new MapServiceIllegalArgumentException(code, message, false);
        } else {
            return new TimefoldRuntimeException(code, message, false);
        }
    }

    /**
     * Parses a {@code Retry-After} header value, which is either a number of seconds to wait or an
     * HTTP-date after which the request may be retried. Returns {@code null} when the header is absent
     * or cannot be parsed.
     */
    static Duration parseRetryAfter(String retryAfter) {
        if (retryAfter == null || retryAfter.isBlank()) {
            return null;
        }
        String value = retryAfter.trim();
        try {
            long seconds = Long.parseLong(value);
            return seconds <= 0 ? Duration.ZERO : Duration.ofSeconds(seconds);
        } catch (NumberFormatException e) {
            // Not a delay in seconds; try the HTTP-date form below.
        }
        try {
            Instant retryAt = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            Duration wait = Duration.between(Instant.now(), retryAt);
            return wait.isNegative() ? Duration.ZERO : wait;
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
