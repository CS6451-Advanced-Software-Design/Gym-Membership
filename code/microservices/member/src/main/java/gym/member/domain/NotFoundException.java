package gym.member.domain;

/**
 * Thrown when a request names a member that doesn't exist.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String type, Object id) {
        super(type + " " + id + " not found");
    }
}
