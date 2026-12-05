package gym.scheduling.port.out;

import gym.scheduling.domain.Notification;

/**
 * Driven port for telling a member about something, e.g. a waitlist promotion.
 * Services send and move on: how the message is delivered is the adapter's job.
 */
public interface NotificationSender {

    void send(Notification notification);
}
