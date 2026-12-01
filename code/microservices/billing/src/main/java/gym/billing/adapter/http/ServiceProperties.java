package gym.billing.adapter.http;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the services Billing calls are, under {@code gym.services}. Set through MEMBER_URI and MEMBERSHIP_URI,
 * so Compose can point them at the containers.
 *
 * @param member the Member service
 * @param membership the Membership service
 * @param connectTimeout how long to wait for a connection before the service counts as down
 * @param readTimeout how long to wait for an answer
 */
@ConfigurationProperties("gym.services")
public record ServiceProperties(URI member, URI membership, Duration connectTimeout, Duration readTimeout) {
}
