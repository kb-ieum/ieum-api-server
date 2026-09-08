package com.kbieum.backend.finance.payment;

import com.kbieum.backend.contract.value.ActionProgressId;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class PreparedBillPaymentStore {
    private final Map<String, BillPaymentPreparationService.PreparedBillPayment> entries =
            new ConcurrentHashMap<>();

    public void put(ActionProgressId id, BillPaymentPreparationService.PreparedBillPayment payment) {
        entries.put(id.value(), payment);
    }

    public Optional<BillPaymentPreparationService.PreparedBillPayment> find(ActionProgressId id) {
        return Optional.ofNullable(entries.get(id.value()));
    }

    public void remove(ActionProgressId id) {
        entries.remove(id.value());
    }
}
