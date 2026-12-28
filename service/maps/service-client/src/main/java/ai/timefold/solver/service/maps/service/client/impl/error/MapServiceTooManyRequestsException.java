package ai.timefold.solver.service.maps.service.client.impl.error;

import java.time.Duration;

import ai.timefold.solver.service.definition.internal.error.TimefoldRuntimeException;

/**
 * Thrown when the map service refuses a request with HTTP 429 (Too Many Requests).
 *
 * <p>
 * Unlike {@link MapServiceIllegalArgumentException}, this failure is transient: the same request may succeed
 * once the rate limit resets, so callers are expected to retry it, waiting for the {@code Retry-After}
 * period advertised by the service when one is present.
 * </p>
 */
public class MapServiceTooManyRequestsException extends TimefoldRuntimeException {

    /** Upper bound on how long a single retry waits for the rate limit to reset. */
    static final Duration MAX_RETRY_AFTER = Duration.ofSeconds(60);

    private final Duration retryAfter;

    public MapServiceTooManyRequestsException(String code, String message, boolean recoverable,
            Duration retryAfter) {
        super(code, message, recoverable);
        this.retryAfter = retryAfter;
    }

    public MapServiceTooManyRequestsException(String code, String message, Duration retryAfter) {
        this(code, message, true, retryAfter);
    }

    /**
     * How long the map service asked the caller to wait before retrying, as advertised through the
     * {@code Retry-After} response header, or {@code null} when the service did not advertise a wait.
     */
    public Duration getRetryAfter() {
        return retryAfter;
    }

    /**
     * Waits for the advertised {@code Retry-After} period (capped at {@link #MAX_RETRY_AFTER}) before the
     * caller retries the refused request. Does nothing when no wait was advertised.
     */
    public void awaitRetryAfter() {
        if (retryAfter == null || retryAfter.isZero() || retryAfter.isNegative()) {
            return;
        }
        Duration wait = retryAfter.compareTo(MAX_RETRY_AFTER) > 0 ? MAX_RETRY_AFTER : retryAfter;
        try {
            Thread.sleep(wait.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
