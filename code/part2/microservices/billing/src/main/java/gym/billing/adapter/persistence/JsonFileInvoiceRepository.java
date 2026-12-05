package gym.billing.adapter.persistence;

import gym.billing.domain.Invoice;
import gym.billing.port.out.InvoiceRepository;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JsonFileInvoiceRepository extends JsonFileRepository<Invoice, String> implements InvoiceRepository {

    public JsonFileInvoiceRepository(PersistenceProperties properties, JsonMapper mapper) {
        super(properties.directory().resolve("invoices.json"), Invoice.class, Invoice::id, mapper);
    }
}
