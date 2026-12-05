package gym.membership.port.out;

/**
 * Thrown when a service Membership depends on doesn't answer. The monolith never needed it: a method call
 * can't time out. Across the network it can, so the use cases decide what to undo, and the client gets 503.
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String service, Throwable cause) {
        super("The " + service + " service is unavailable, please try again", cause);
    }
}
