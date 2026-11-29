package gym.gateway.interceptor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Dispatcher (POSA2): keeps the registered concrete interceptors and calls them back at each interception point.
 *
 * <p>It offers the same interface its interceptors offer, so the framework hook only ever talks to one
 * {@link RequestInterceptor}. Interceptors run in priority order, lowest first, on the way in, and in reverse
 * order on the way out.
 */
public class RequestDispatcher implements RequestInterceptor {

    private record Registration(RequestInterceptor interceptor, int priority) {
    }

    private final List<Registration> registrations = new CopyOnWriteArrayList<>();

    /**
     * @param priority lower runs earlier before the request, and later after it
     */
    public void register(RequestInterceptor interceptor, int priority) {
        registrations.add(new Registration(interceptor, priority));
        registrations.sort(Comparator.comparingInt(Registration::priority));
    }

    public void remove(RequestInterceptor interceptor) {
        registrations.removeIf(registration -> registration.interceptor() == interceptor);
    }

    @Override
    public void onBefore(RequestContext context) {
        inOrder().forEach(interceptor -> interceptor.onBefore(context));
    }

    @Override
    public void onAfter(RequestContext context) {
        inOrder().reversed().forEach(interceptor -> interceptor.onAfter(context));
    }

    @Override
    public void onFailure(RequestContext context) {
        inOrder().reversed().forEach(interceptor -> interceptor.onFailure(context));
    }

    /**
     * A snapshot, so an interceptor registered or removed mid-request doesn't affect that request.
     */
    private List<RequestInterceptor> inOrder() {
        List<RequestInterceptor> interceptors = new ArrayList<>();
        registrations.forEach(registration -> interceptors.add(registration.interceptor()));
        return interceptors;
    }
}
