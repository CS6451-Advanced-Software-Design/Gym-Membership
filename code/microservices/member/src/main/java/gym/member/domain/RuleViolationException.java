package gym.member.domain;

/**
 * Thrown when a request is well formed but breaks a business rule,
 * e.g. checking in while the membership's state or plan refuses it.
 */
public class RuleViolationException extends RuntimeException {

    public RuleViolationException(String message) {
        super(message);
    }
}
