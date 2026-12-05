package gym.membership.adapter.http;

import gym.membership.domain.NotFoundException;
import gym.membership.domain.RuleViolationException;
import gym.membership.port.out.ServiceUnavailableException;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * Turns another service's error into our own exceptions: 404 becomes NotFoundException, 422 becomes
 * RuleViolationException, and no answer becomes {@link ServiceUnavailableException}.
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
     * The error message from the other service's problem response.
     */
    private static String detail(HttpClientErrorException exception) {
        try {
            ProblemDetail problem = exception.getResponseBodyAs(ProblemDetail.class);
            if (problem != null && problem.getDetail() != null) {
                return problem.getDetail();
            }
        } catch (RuntimeException unreadable) {
            // Not a problem response, so use the status line instead
        }
        return exception.getStatusCode() + " " + exception.getStatusText();
    }
}
