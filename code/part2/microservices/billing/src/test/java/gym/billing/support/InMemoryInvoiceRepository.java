package gym.billing.support;

import gym.billing.domain.Invoice;
import gym.billing.port.out.InvoiceRepository;

public class InMemoryInvoiceRepository extends InMemoryRepository<Invoice, String> implements InvoiceRepository {

    public InMemoryInvoiceRepository() {
        super(Invoice::id);
    }
}
