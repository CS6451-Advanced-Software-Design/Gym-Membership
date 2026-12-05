package gym.member.adapter.http;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the services Member calls are, under {@code gym.services}. Set through MEMBERSHIP_URI, so Compose
 * can point it at the container.
 *
 * @param membership the Membership service, for the check-in rule
 * @param connectTimeout how long to wait for a connection before the service counts as down
 * @param readTimeout how long to wait for an answer
 */
@ConfigurationProperties("gym.services")
public record ServiceProperties(URI membership, Duration connectTimeout, Duration readTimeout) {
}
