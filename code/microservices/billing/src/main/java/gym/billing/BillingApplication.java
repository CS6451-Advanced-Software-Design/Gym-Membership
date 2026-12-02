package gym.billing;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The Billing service: invoices, card payments and referral credits, the Part 1 Billing feature.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class BillingApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(BillingApplication.class, arguments);
    }

    /**
     * Services read the time from this clock instead of calling now() directly,
     * so tests can fix the date for pro-rating, the referral cap and the early-exit fee.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
