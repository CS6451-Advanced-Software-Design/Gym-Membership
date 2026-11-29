package gym.member;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * The Member service. It owns the members' profiles and nothing else, so it depends on no other service:
 * Membership asks it for a member, never the other way round.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class MemberApplication {

    public static void main(String[] arguments) {
        SpringApplication.run(MemberApplication.class, arguments);
    }
}
