package gym.membership.adapter.http;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where the services Membership calls are, under {@code gym.services}. Set through MEMBER_URI and
 * BILLING_URI, so Compose can point them at the containers.
 *
 * @param member the Member service
 * @param billing the Billing service
 * @param connectTimeout how long to wait for a connection before the service counts as down
 * @param readTimeout how long to wait for an answer
 */
@ConfigurationProperties("gym.services")
public record ServiceProperties(URI member, URI billing, Duration connectTimeout, Duration readTimeout) {
}
