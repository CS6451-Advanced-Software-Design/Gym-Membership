package gym.scheduling;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * The Scheduling service: classes, bookings, waitlist and undo, the Part 1 Booking feature.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SchedulingApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(SchedulingApplication.class, arguments);
    }

    /**
     * Services read the time from this clock instead of calling now() directly,
     * so tests can fix the date for class times, waitlists and the late-cancellation window.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
