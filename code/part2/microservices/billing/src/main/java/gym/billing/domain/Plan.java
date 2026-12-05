package gym.billing.domain;

import java.util.Objects;

/**
 * A plan's price as the Membership service lists it on {@code GET /plans}. Membership owns the plans, so Billing
 * asks for the price instead of keeping a copy that could drift.
 *
 * @param plan the plan, e.g. {@code MONTHLY}
 * @param price per month, or per year when {@code paidYearly}
 * @param paidYearly {@code true} for the Annual plan, paid upfront (BR-M1)
 */
public record Plan(String plan, Money price, boolean paidYearly) {

    public Plan {
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(price, "price");
    }
}
