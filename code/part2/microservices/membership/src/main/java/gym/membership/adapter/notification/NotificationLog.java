package gym.membership.adapter.notification;

import gym.membership.domain.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Delivers notifications by logging them, in place of email or push messages.
 */
@Component
public class NotificationLog {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationLog.class);

    @EventListener
    public void deliver(Notification notification) {
        LOGGER.info("notify member {}: {} - {}", notification.memberId(), notification.subject(), notification.message());
    }
}
