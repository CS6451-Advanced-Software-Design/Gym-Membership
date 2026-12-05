package gym.membership.service;

import gym.membership.domain.Invoice;
import gym.membership.domain.Membership;
import gym.membership.domain.MembershipStatus;
import gym.membership.domain.Notification;
import gym.membership.port.in.RunDailyChecksUseCase;
import gym.membership.port.out.Billing;
import gym.membership.port.out.MembershipRepository;
import gym.membership.port.out.NotificationSender;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * UC13: the Clock actor's daily sweep across every membership (ends trials and freezes that are over, lapses
 * unpaid memberships, cancels ones lapsed 60 days). The Part 1 code, with the invoices now read from Billing
 * over its port instead of from the shared invoice repository.
 */
@Service
public class MembershipDailyChecksService implements RunDailyChecksUseCase {

    private final MembershipRepository memberships;
    private final Billing billing;
    private final NotificationSender notifications;
    private final Clock clock;

    public MembershipDailyChecksService(MembershipRepository memberships, Billing billing,
            NotificationSender notifications, Clock clock) {
        this.memberships = memberships;
        this.billing = billing;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public List<Membership> runDailyChecks() {
        LocalDate today = LocalDate.now(clock);
        List<Membership> changed = new ArrayList<>();
        for (Membership before : memberships.findAll()) {
            if (before.status() == MembershipStatus.CANCELLED) {
                continue;
            }
            Membership after = recordUnpaidInvoices(before, today).checkOn(today);
            if (after.equals(before)) {
                continue;
            }
            if (after.status() == MembershipStatus.CANCELLED) {
                billing.billFinal(after.membershipId());
            }
            memberships.save(after);
            if (after.status() != before.status()) {
                String status = after.status().name().toLowerCase(Locale.ROOT);
                notifications.send(new Notification(after.memberId(), "Membership " + status, "Your membership is now " + status + "."));
            }
            changed.add(after);
        }
        return changed;
    }

    /**
     * BR-M4: brings the count of declined payments in a row up to date with the invoices Billing has issued,
     * newest first. Counting from the invoices makes the daily checks safe to repeat.
     */
    private Membership recordUnpaidInvoices(Membership membership, LocalDate today) {
        int unpaid = 0;
        for (Invoice invoice : billing.invoicesFor(membership.membershipId())) {
            if (invoice.paid()) {
                break;
            }
            unpaid++;
        }
        if (unpaid == 0 && membership.failedPayments() > 0) {
            return membership.recordPayment(true, today);
        }
        Membership updated = membership;
        for (int failed = membership.failedPayments(); failed < unpaid; failed++) {
            updated = updated.recordPayment(false, today);
        }
        return updated;
    }
}
