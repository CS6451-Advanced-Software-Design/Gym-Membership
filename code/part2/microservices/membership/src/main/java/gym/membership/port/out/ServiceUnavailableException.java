package gym.membership.port.out;

/**
 * Thrown when the Member or Billing service doesn't answer. The client gets a 503.
 */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String service, Throwable cause) {
        super("The " + service + " service is unavailable, please try again", cause);
    }
}
