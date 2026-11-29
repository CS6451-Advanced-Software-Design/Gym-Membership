/**
 * The Interceptor pattern (POSA2) at the gateway, carried over from the monolith's {@code gym.interceptor}.
 *
 * <p>In Part 1 the interception point was a call to a use case inside one process. With the system split into
 * services, the place every request still passes through is the gateway, so the interception point becomes a
 * routed request. The roles are unchanged: {@link gym.gateway.interceptor.RequestInterceptor} is the callback
 * interface, {@link gym.gateway.interceptor.RequestContext} the context object,
 * {@link gym.gateway.interceptor.RequestDispatcher} the dispatcher, and
 * {@link gym.gateway.interceptor.RequestInterception} the framework hook that raises the events.
 */
package gym.gateway.interceptor;
