package com.kbieum.backend.auth.user;

import com.kbieum.backend.contract.port.AddressPort;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AddressAdapter implements AddressPort {

    private final AddressRepository addressRepository;

    @Override
    public Optional<AddressView> findById(String addressId) {
        return addressRepository.findById(addressId)
                .map(address -> new AddressView(
                        address.getAddressId(),
                        address.getAddressText(),
                        address.getLat(),
                        address.getLng()));
    }
}
