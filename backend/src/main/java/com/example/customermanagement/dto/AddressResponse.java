package com.example.customermanagement.dto;

public class AddressResponse {

    private final Long id;
    private final String addressLine1;
    private final String addressLine2;
    private final String city;
    private final String country;

    public AddressResponse(Long id, String addressLine1, String addressLine2, String city, String country) {
        this.id = id;
        this.addressLine1 = addressLine1;
        this.addressLine2 = addressLine2;
        this.city = city;
        this.country = country;
    }

    public Long getId() {
        return id;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
    }

    public String getCity() {
        return city;
    }

    public String getCountry() {
        return country;
    }
}
