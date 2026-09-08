package com.kbieum.backend.finance.transfer;

import com.kbieum.backend.contract.value.ActionProgressId;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class PreparedTransferStore {
    private final Map<String, TransferPreparationService.PreparedTransfer> entries = new ConcurrentHashMap<>();

    public void put(ActionProgressId id, TransferPreparationService.PreparedTransfer transfer) {
        entries.put(id.value(), transfer);
    }

    public Optional<TransferPreparationService.PreparedTransfer> find(ActionProgressId id) {
        return Optional.ofNullable(entries.get(id.value()));
    }

    public void remove(ActionProgressId id) {
        entries.remove(id.value());
    }
}
