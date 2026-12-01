package gym.member.port.out;

import gym.member.domain.Notification;

/**
 * Driven port for telling a member about something, e.g. a successful check-in. Services send and move on:
 * how the message is delivered is the adapter's job.
 */
public interface NotificationSender {

    void send(Notification notification);
}
