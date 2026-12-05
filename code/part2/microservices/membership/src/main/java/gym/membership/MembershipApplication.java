package gym.membership;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The Membership service: the plans on offer and every membership's lifecycle.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class MembershipApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(MembershipApplication.class, arguments);
    }

    /**
     * The services read the time from this clock, so tests can set the date.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
