package gym.gateway;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path;

import gym.gateway.interceptor.RequestInterception;
import java.net.URI;
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Which service owns which URL. The paths are the monolith's own, so the API clients see doesn't change.
 *
 * <p>Routes are tried in order, so the ones that carve a path out of another service's prefix come first:
 * a member's check-ins and undo sit under /members, and a membership's invoices under /memberships.
 * Every route passes through the same {@link RequestInterception}, the gateway's interception point.
 */
@Configuration
public class RouteConfiguration {

    @Bean
    public RouterFunction<ServerResponse> routes(ServiceProperties services, RequestInterception interception) {
        return route("attendance", services.attendance(), interception,
                "/members/{memberId}/check-ins", "/bookings/{bookingId}/attended", "/bookings/{bookingId}/no-show")
                .and(route("scheduling", services.scheduling(), interception,
                        "/members/{memberId}/bookings/undo", "/classes/**", "/bookings/**"))
                .and(route("member", services.member(), interception,
                        "/members/{memberId}"))
                .and(route("billing", services.billing(), interception,
                        "/memberships/{membershipId}/invoices", "/billing-runs"))
                .and(route("membership", services.membership(), interception,
                        "/plans", "/memberships/**", "/membership-checks"));
    }

    private static RouterFunction<ServerResponse> route(String id, URI service, RequestInterception interception,
            String... paths) {
        return GatewayRouterFunctions.route(id)
                .route(path(paths), http())
                .before(uri(service))
                .filter(interception)
                .build();
    }
}
