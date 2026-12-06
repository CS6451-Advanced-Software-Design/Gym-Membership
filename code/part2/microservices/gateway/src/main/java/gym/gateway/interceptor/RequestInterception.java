package gym.gateway.interceptor;

import java.time.Duration;
import java.util.UUID;
import org.springframework.cloud.gateway.server.mvc.common.MvcUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * The framework hook: a gateway filter on every route that raises the interception events around forwarding.
 * It also gives each request an id (or keeps the caller's) and passes exactly one on, so a service can log the same
 * id, and names the route that answered in the response's X-Gateway-Route header.
 *
 * <p>A service that can't be reached is answered with 503 Service Unavailable, naming the service, instead of a
 * bare 500; anything else that goes wrong is rethrown once the interceptors have seen it.
 *
 * <p>A service that sleeps when idle (as on Railway) takes several seconds to wake, and the first connection to it
 * fails meanwhile. For up to the wake timeout, a GET or HEAD that can't reach its service is tried again each second
 * instead of answered with 503. Other methods are never repeated, so a write can't happen twice.
 */
public class RequestInterception implements HandlerFilterFunction<ServerResponse, ServerResponse> {

    public static final String REQUEST_ID = "X-Request-Id";

    /**
     * Names the route that answered, i.e. the service, so a client or a test can see where a request went.
     */
    public static final String ROUTE = "X-Gateway-Route";

    private static final Duration RETRY_INTERVAL = Duration.ofSeconds(1);

    private final RequestInterceptor dispatcher;

    private final Duration wakeTimeout;

    public RequestInterception(RequestInterceptor dispatcher, Duration wakeTimeout) {
        this.dispatcher = dispatcher;
        this.wakeTimeout = wakeTimeout;
    }

    @Override
    public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {
        String requestId = requestId(request);
        String route = request.attribute(MvcUtils.GATEWAY_ROUTE_ID_ATTR).map(String::valueOf).orElse("");
        RequestContext context = new RequestContext(route, request.method().name(), request.path(), requestId);

        dispatcher.onBefore(context);
        long start = System.nanoTime();
        try {
            ServerResponse response = forward(request, next, requestId);
            context.answered(response.statusCode().value(), Duration.ofNanos(System.nanoTime() - start));
            dispatcher.onAfter(context);
            response.headers().set(REQUEST_ID, requestId);
            response.headers().set(ROUTE, route);
            return response;
        } catch (Exception exception) {
            context.failed(exception, Duration.ofNanos(System.nanoTime() - start));
            dispatcher.onFailure(context);
            if (exception instanceof ResourceAccessException) {
                ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                        "The " + route + " service can't be reached");
                return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).header(REQUEST_ID, requestId)
                        .header(ROUTE, route)
                        .body(problem);
            }
            throw exception;
        }
    }

    private ServerResponse forward(ServerRequest request, HandlerFunction<ServerResponse> next, String requestId)
            throws Exception {
        long deadline = System.nanoTime() + wakeTimeout.toNanos();
        while (true) {
            try {
                return next.handle(ServerRequest.from(request)
                        .headers(headers -> headers.set(REQUEST_ID, requestId))
                        .build());
            } catch (ResourceAccessException exception) {
                if (!repeatable(request) || System.nanoTime() + RETRY_INTERVAL.toNanos() > deadline) {
                    throw exception;
                }
                Thread.sleep(RETRY_INTERVAL);
            }
        }
    }

    private static boolean repeatable(ServerRequest request) {
        return HttpMethod.GET.equals(request.method()) || HttpMethod.HEAD.equals(request.method());
    }

    /**
     * @return the caller's id, or a new one if it sent none or a blank one
     */
    private static String requestId(ServerRequest request) {
        String id = request.headers().firstHeader(REQUEST_ID);
        return id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
    }
}
