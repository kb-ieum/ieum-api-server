package com.kbieum.backend.auth.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 해커톤 시연용 거주지 좌표. 실제 서비스에서는 지오코딩 어댑터로 교체한다. */
@Component
public record MockGeoLocation(double lat, double lng) {
    public MockGeoLocation(
            @Value("${app.geocoding.mock-home-lat}") double lat,
            @Value("${app.geocoding.mock-home-lng}") double lng) {
        this.lat = lat;
        this.lng = lng;
    }
}
