package gym.gateway;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where each microservice listens. Set through environment variables (MEMBER_URI and so on), so Docker Compose
 * can point a route at the service's container, or at the monolith until that service exists.
 */
@ConfigurationProperties("gym.services")
public record ServiceProperties(URI member, URI membership, URI attendance, URI scheduling, URI billing) {
}
