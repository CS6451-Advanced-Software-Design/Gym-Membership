package gym.scheduling.support;

import gym.scheduling.domain.Notification;
import gym.scheduling.port.out.NotificationSender;
import java.util.ArrayList;

/**
 * Keeps each notification so a test can look at it.
 */
public class RecordedNotifications extends ArrayList<Notification> implements NotificationSender {

    @Override
    public void send(Notification notification) {
        add(notification);
    }
}
