package gym.membership.adapter.notification;

import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.membership.domain.Notification;
import gym.membership.port.out.NotificationSender;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * The Part 1 notification test: a notification sent through the port reaches its listener over Spring's event
 * bus, inside the Membership service. It also shows the whole service starts with every port wired.
 */
@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class NotificationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("gym.persistence.directory", data::toString);
    }

    @Autowired
    private NotificationSender sender;

    @Test
    void aSentNotificationIsDelivered(CapturedOutput output) {
        sender.send(new Notification("m-1", "Welcome", "Your trial runs until 2026-11-09"));

        assertTrue(output.getOut().contains("notify member m-1: Welcome - Your trial runs until 2026-11-09"));
    }
}
