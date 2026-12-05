package gym.billing.domain;

import java.util.Objects;

/**
 * What Billing reads of a member from the Member service: only what the Corporate and Family discounts need (BR-P2).
 *
 * @param memberId the member id
 * @param employer their employer, or {@code null}
 * @param familyId shared by the members of one family, or {@code null}
 */
public record Member(String memberId, String employer, String familyId) {

    public Member {
        Objects.requireNonNull(memberId, "memberId");
    }

    public boolean isCorporate() {
        return employer != null && !employer.isBlank();
    }

    public boolean hasFamily() {
        return familyId != null && !familyId.isBlank();
    }
}
