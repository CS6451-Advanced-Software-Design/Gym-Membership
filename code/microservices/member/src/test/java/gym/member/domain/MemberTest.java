package gym.member.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MemberTest {

    @Test
    void aMemberNeedsAnIdANameAndAnEmail() {
        assertThrows(NullPointerException.class, () -> new Member(null, "Ann Byrne", "ann@example.com", null, null, null));
        assertThrows(NullPointerException.class, () -> new Member("m-1", null, "ann@example.com", null, null, null));
        assertThrows(NullPointerException.class, () -> new Member("m-1", "Ann Byrne", null, null, null, null));
    }

    @Test
    void anEmployerMakesThemCorporateAndAFamilyIdGivesThemAFamily() {
        Member ann = new Member("m-1", "Ann Byrne", "ann@example.com", null, "Stripe", "byrne");
        Member bob = new Member("m-2", "Bob Ryan", "bob@example.com", null, " ", null);

        assertTrue(ann.isCorporate());
        assertTrue(ann.hasFamily());
        assertFalse(bob.isCorporate());
        assertFalse(bob.hasFamily());
    }

    @Test
    void newDetailsKeepTheMemberId() {
        Member ann = new Member("m-1", "Ann Byrne", "ann@example.com", null, null, null);

        Member rejoined = ann.withDetails("Ann Byrne", "ann@example.com", null, "Stripe", null);

        assertEquals("m-1", rejoined.memberId());
        assertEquals("Stripe", rejoined.employer());
    }
}
