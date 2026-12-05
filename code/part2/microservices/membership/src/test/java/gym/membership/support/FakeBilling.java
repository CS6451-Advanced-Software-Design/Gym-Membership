package gym.membership.support;

import gym.membership.domain.Invoice;
import gym.membership.domain.Money;
import gym.membership.domain.RuleViolationException;
import gym.membership.port.out.Billing;
import gym.membership.port.out.ServiceUnavailableException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Billing service, faked in memory. It issues invoices of a fixed amount and declines the cards of the
 * memberships in {@link #declined}, or every card while {@link #declineEveryCard} is set, which is all Membership can see of Billing anyway.
 */
public class FakeBilling implements Billing {

    public final Set<String> declined = new HashSet<>();
    public final List<String> referralCredits = new ArrayList<>();
    public final List<String> finalBills = new ArrayList<>();
    public boolean declineEveryCard;
    public boolean down;
    private final Map<String, List<Invoice>> invoices = new LinkedHashMap<>();
    private int next;

    @Override
    public Invoice billFirstMonth(String membershipId, LocalDate joined) {
        checkUp();
        return issue(membershipId, YearMonth.from(joined), Money.euros(45));
    }

    @Override
    public Invoice billFinal(String membershipId) {
        checkUp();
        finalBills.add(membershipId);
        return issue(membershipId, YearMonth.of(2099, 1), Money.ZERO);
    }

    @Override
    public Money creditReferral(String membershipId) {
        checkUp();
        referralCredits.add(membershipId);
        return Money.euros(20);
    }

    @Override
    public List<Invoice> payArrears(String membershipId) {
        checkUp();
        List<Invoice> unpaid = invoicesFor(membershipId).stream().filter(invoice -> !invoice.paid()).toList();
        if (unpaid.isEmpty()) {
            throw new RuleViolationException("Membership " + membershipId + " has no arrears");
        }
        if (declines(membershipId)) {
            return List.of();
        }
        List<Invoice> all = invoices.get(membershipId);
        all.replaceAll(invoice -> new Invoice(invoice.id(), invoice.membershipId(), invoice.period(), invoice.charges(),
                invoice.discount(), invoice.total(), true));
        return unpaid;
    }

    @Override
    public List<Invoice> invoicesFor(String membershipId) {
        checkUp();
        List<Invoice> all = new ArrayList<>(invoices.getOrDefault(membershipId, List.of()));
        all.sort((a, b) -> b.period().compareTo(a.period()));
        return all;
    }

    /**
     * A monthly billing run's invoice, as if Billing had issued it.
     */
    public Invoice bill(String membershipId, YearMonth period) {
        return issue(membershipId, period, Money.euros(45));
    }

    private Invoice issue(String membershipId, YearMonth period, Money total) {
        boolean paid = total.isZero() || !declines(membershipId);
        Invoice invoice = new Invoice("i-" + ++next, membershipId, period, List.of(), Money.ZERO, total, paid);
        invoices.computeIfAbsent(membershipId, id -> new ArrayList<>()).add(invoice);
        return invoice;
    }

    private boolean declines(String membershipId) {
        return declineEveryCard || declined.contains(membershipId);
    }

    private void checkUp() {
        if (down) {
            throw new ServiceUnavailableException("Billing", null);
        }
    }
}
