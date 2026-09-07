package com.kbieum.backend.auth.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

/** 회원가입에서 받은 집 주소. 좌표는 주소/방문 기능이 확정한 뒤 채운다. */
@Entity
@Table(name = "address")
@Getter
public class Address {

    @Id
    @Column(name = "address_id", columnDefinition = "text")
    private String addressId;

    @Column(name = "address_text", nullable = false, columnDefinition = "text")
    private String addressText;

    @Column(name = "lat")
    private Double lat;

    @Column(name = "lng")
    private Double lng;

    protected Address() {
    }

    public Address(String addressId, String addressText) {
        this.addressId = addressId;
        this.addressText = addressText;
    }

    public void recordCoordinates(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
    }
}
