package gym.gateway.interceptor;

import java.time.Duration;
import java.util.Optional;

/**
 * Context object (POSA2 Interceptor): the handle a concrete interceptor uses to query one routed request.
 * Read only for interceptors, so a faulty one can't change what is forwarded.
 */
public final class RequestContext {

    private final String route;
    private final String method;
    private final String path;
    private final String requestId;
    private Integer status;
    private Throwable failure;
    private Duration elapsed;

    RequestContext(String route, String method, String path, String requestId) {
        this.route = route;
        this.method = method;
        this.path = path;
        this.requestId = requestId;
    }

    /**
     * @return the route that matched, which is the service the request goes to, e.g. {@code billing}
     */
    public String route() {
        return route;
    }

    public String method() {
        return method;
    }

    public String path() {
        return path;
    }

    /**
     * @return the id sent to the service in the X-Request-Id header, so its own logs can be matched to this request
     */
    public String requestId() {
        return requestId;
    }

    /**
     * @return the HTTP status the service answered with, empty before it answers or if it couldn't be reached
     */
    public Optional<Integer> status() {
        return Optional.ofNullable(status);
    }

    /**
     * @return what forwarding threw, empty unless it failed
     */
    public Optional<Throwable> failure() {
        return Optional.ofNullable(failure);
    }

    /**
     * @return how long the service took, or {@link Duration#ZERO} before it answers
     */
    public Duration elapsed() {
        return elapsed == null ? Duration.ZERO : elapsed;
    }

    void answered(int status, Duration elapsed) {
        this.status = status;
        this.elapsed = elapsed;
    }

    void failed(Throwable failure, Duration elapsed) {
        this.failure = failure;
        this.elapsed = elapsed;
    }
}
