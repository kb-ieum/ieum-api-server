package com.kbieum.backend.auth.user;

import com.kbieum.backend.contract.port.HomeLocationPort;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HomeLocationAdapter implements HomeLocationPort {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;

    @Override
    public Optional<HomeLocation> findHome(String userId) {
        return userRepository.findById(userId)
                .map(User::getHomeAddressId)
                .flatMap(addressRepository::findById)
                .filter(address -> address.getLat() != null && address.getLng() != null)
                .map(address -> new HomeLocation(address.getLat(), address.getLng()));
    }
}
