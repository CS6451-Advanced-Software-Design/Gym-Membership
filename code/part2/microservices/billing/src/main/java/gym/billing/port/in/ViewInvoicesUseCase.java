package gym.billing.port.in;

import gym.billing.domain.Invoice;
import java.util.List;

/**
 * UC11 View Invoices.
 */
public interface ViewInvoicesUseCase {

    /**
     * @return the membership's invoices, newest month first
     * @throws gym.billing.domain.NotFoundException if the membership has no billing account
     */
    List<Invoice> invoicesFor(String membershipId);
}
