package ai.timefold.solver.service.maps.service.client.impl.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;

import ai.timefold.solver.service.definition.internal.error.TimefoldRuntimeException;

import org.junit.jupiter.api.Test;

class MapServiceExceptionMapperTest {

    private final MapServiceExceptionMapper mapper = new MapServiceExceptionMapper();

    @Test
    void tooManyRequestsWithRetryAfterIsRetryable() {
        Response response = Response.status(429).header(HttpHeaders.RETRY_AFTER, "7").build();

        Exception exception = mapper.toThrowable(response);

        assertThat(exception).isInstanceOf(MapServiceTooManyRequestsException.class)
                .isNotInstanceOf(MapServiceIllegalArgumentException.class);
        MapServiceTooManyRequestsException tooManyRequests = (MapServiceTooManyRequestsException) exception;
        assertThat(tooManyRequests.getRetryAfter()).isEqualTo(Duration.ofSeconds(7));
        assertThat(tooManyRequests.isRecoverable()).isTrue();
    }

    @Test
    void tooManyRequestsWithoutRetryAfterIsRetryable() {
        Response response = Response.status(429).build();

        Exception exception = mapper.toThrowable(response);

        assertThat(exception).isInstanceOf(MapServiceTooManyRequestsException.class);
        MapServiceTooManyRequestsException tooManyRequests = (MapServiceTooManyRequestsException) exception;
        assertThat(tooManyRequests.getRetryAfter()).isNull();
        assertThat(tooManyRequests.isRecoverable()).isTrue();
    }

    @Test
    void otherClientErrorsAreIllegalArguments() {
        Response response = Response.status(Response.Status.BAD_REQUEST).build();

        Exception exception = mapper.toThrowable(response);

        assertThat(exception).isInstanceOf(MapServiceIllegalArgumentException.class);
        assertThat(((TimefoldRuntimeException) exception).isRecoverable()).isFalse();
    }

    @Test
    void serverErrorsAreNotIllegalArguments() {
        Response response = Response.status(Response.Status.INTERNAL_SERVER_ERROR).build();

        Exception exception = mapper.toThrowable(response);

        assertThat(exception).isInstanceOf(TimefoldRuntimeException.class)
                .isNotInstanceOf(MapServiceIllegalArgumentException.class)
                .isNotInstanceOf(MapServiceTooManyRequestsException.class);
    }
}
