package gym.port.out;

import gym.domain.Notification;

/**
 * Port for sending a member a message, e.g. a welcome or a failed payment. The adapter decides how it is
 * delivered.
 */
public interface NotificationSender {

    void send(Notification notification);
}
