package gym.scheduling.adapter.http;

import gym.scheduling.domain.NotFoundException;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.out.ServiceUnavailableException;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * Turns another service's answer back into the exceptions the use cases already handle, so a 404 or 422
 * from Membership or Billing reads the same as it did when they were method calls, and a service that doesn't answer
 * becomes {@link ServiceUnavailableException}.
 */
final class Calls {

    private Calls() {
    }

    static <T> T call(String service, Supplier<T> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException exception) {
            String detail = detail(exception);
            if (exception.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                throw new NotFoundException(detail);
            }
            if (exception.getStatusCode().isSameCodeAs(HttpStatus.UNPROCESSABLE_CONTENT)) {
                throw new RuleViolationException(detail);
            }
            throw new IllegalStateException(service + " refused the request: " + detail, exception);
        } catch (HttpServerErrorException | ResourceAccessException exception) {
            throw new ServiceUnavailableException(service, exception);
        }
    }

    /**
     * The {@code detail} of an RFC 9457 problem, which every service answers errors with.
     */
    private static String detail(HttpClientErrorException exception) {
        try {
            ProblemDetail problem = exception.getResponseBodyAs(ProblemDetail.class);
            if (problem != null && problem.getDetail() != null) {
                return problem.getDetail();
            }
        } catch (RuntimeException unreadable) {
            // Not a problem response, so fall back to the status line
        }
        return exception.getStatusCode() + " " + exception.getStatusText();
    }
}
