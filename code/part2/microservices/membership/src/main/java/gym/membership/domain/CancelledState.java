package gym.membership.domain;

/**
 * The last state: everything is refused, even cancelling again.
 */
public class CancelledState extends MembershipState {

    @Override
    public MembershipStatus status() {
        return MembershipStatus.CANCELLED;
    }

    @Override
    public Membership cancel(Membership membership) {
        throw refused(membership, "be cancelled");
    }
}
