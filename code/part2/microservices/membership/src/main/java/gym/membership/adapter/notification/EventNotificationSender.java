package gym.membership.adapter.notification;

import gym.membership.domain.Notification;
import gym.membership.port.out.NotificationSender;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Sends each notification as a Spring event (our message bus). Listeners such as {@link NotificationLog}
 * deliver it, so a new channel is just a new listener.
 */
@Component
public class EventNotificationSender implements NotificationSender {

    private final ApplicationEventPublisher events;

    public EventNotificationSender(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    public void send(Notification notification) {
        events.publishEvent(notification);
    }
}
