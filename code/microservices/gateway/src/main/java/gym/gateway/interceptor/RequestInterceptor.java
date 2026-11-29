package gym.gateway.interceptor;

/**
 * Interceptor (POSA2): the callback interface for the request interception group.
 * One hook method per interception point. A concrete interceptor overrides only the hooks it needs.
 *
 * <pre>
 *   Idle --request--> [onBefore] --> Forwarded --service answers--> [onAfter]   --> Idle
 *                                              \--unreachable-----> [onFailure] --> Idle
 * </pre>
 */
public interface RequestInterceptor {

    /**
     * Called before the request is forwarded. Throwing here stops it.
     */
    default void onBefore(RequestContext context) {
    }

    /**
     * Called after the service answered, with any status. {@link RequestContext#status()} holds it.
     */
    default void onAfter(RequestContext context) {
    }

    /**
     * Called when forwarding throws, e.g. the service is down. {@link RequestContext#failure()} holds the
     * exception, which is rethrown once every interceptor has seen it.
     */
    default void onFailure(RequestContext context) {
    }
}
