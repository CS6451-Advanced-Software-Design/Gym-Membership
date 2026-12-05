package gym.member;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

/**
 * The Member service: profiles, check-in, marking a booking attended/no-show, and notifications - the Part 1
 * Member feature, plus Attendance (folded in, since check-in was Member's in Part 1).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MemberApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(MemberApplication.class, arguments);
    }

    /**
     * Services read the time from this clock instead of calling now() directly, so tests can fix the date
     * for check-ins and no-show windows.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
