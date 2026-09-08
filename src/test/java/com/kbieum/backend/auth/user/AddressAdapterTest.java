package com.kbieum.backend.auth.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.port.AddressPort;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AddressAdapterTest {

    private final AddressRepository repository = mock(AddressRepository.class);
    private final AddressAdapter adapter = new AddressAdapter(repository);

    @Test
    void 주소의_표시정보와_좌표를_조회한다() {
        Address address = new Address("ad_hospital", "○○정형외과");
        address.recordCoordinates(37.5012, 127.0396);
        when(repository.findById("ad_hospital")).thenReturn(Optional.of(address));

        assertThat(adapter.findById("ad_hospital"))
                .contains(new AddressPort.AddressView(
                        "ad_hospital", "○○정형외과", 37.5012, 127.0396));
    }

    @Test
    void 주소가_없으면_빈값을_반환한다() {
        when(repository.findById("ad_missing")).thenReturn(Optional.empty());

        assertThat(adapter.findById("ad_missing")).isEmpty();
    }
}
