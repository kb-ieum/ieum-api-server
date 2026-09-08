package com.kbieum.backend.auth.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.port.HomeLocationPort;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HomeLocationAdapterTest {
    private final UserRepository users = mock(UserRepository.class);
    private final AddressRepository addresses = mock(AddressRepository.class);
    private final HomeLocationAdapter adapter = new HomeLocationAdapter(users, addresses);

    @Test
    void 집_주소에_좌표가_있으면_돌려준다() {
        User user = new User("us_1", "01011110001", "홍길동", Instant.EPOCH, "addr_1");
        Address address = new Address("addr_1", "경상북도 울진군");
        address.recordCoordinates(36.9, 129.3);
        when(users.findById("us_1")).thenReturn(Optional.of(user));
        when(addresses.findById("addr_1")).thenReturn(Optional.of(address));

        Optional<HomeLocationPort.HomeLocation> home = adapter.findHome("us_1");

        assertThat(home).contains(new HomeLocationPort.HomeLocation(36.9, 129.3));
    }

    @Test
    void 좌표가_아직_없으면_비어있다() {
        User user = new User("us_1", "01011110001", "홍길동", Instant.EPOCH, "addr_1");
        Address address = new Address("addr_1", "경상북도 울진군");
        when(users.findById("us_1")).thenReturn(Optional.of(user));
        when(addresses.findById("addr_1")).thenReturn(Optional.of(address));

        assertThat(adapter.findHome("us_1")).isEmpty();
    }

    @Test
    void 사용자가_없으면_비어있다() {
        when(users.findById("us_1")).thenReturn(Optional.empty());

        assertThat(adapter.findHome("us_1")).isEmpty();
    }
}
