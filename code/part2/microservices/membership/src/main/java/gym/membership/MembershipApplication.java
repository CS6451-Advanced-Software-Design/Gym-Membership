package gym.membership;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The Membership service: the plans on offer and every membership's lifecycle, the Part 1 Membership feature.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class MembershipApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(MembershipApplication.class, arguments);
    }

    /**
     * Services read the time from this clock instead of calling now() directly,
     * so tests can fix the date for trials, freezes and the daily checks.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
