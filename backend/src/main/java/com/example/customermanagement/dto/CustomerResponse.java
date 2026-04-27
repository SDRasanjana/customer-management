package com.example.customermanagement.dto;

import java.time.LocalDate;
import java.util.List;

public class CustomerResponse {

    private final Long id;
    private final String name;
    private final LocalDate dateOfBirth;
    private final String nicNumber;
    private final List<String> mobileNumbers;
    private final List<AddressResponse> addresses;
    private final List<FamilyMemberResponse> familyMembers;

    public CustomerResponse(
            Long id,
            String name,
            LocalDate dateOfBirth,
            String nicNumber,
            List<String> mobileNumbers,
            List<AddressResponse> addresses,
            List<FamilyMemberResponse> familyMembers
    ) {
        this.id = id;
        this.name = name;
        this.dateOfBirth = dateOfBirth;
        this.nicNumber = nicNumber;
        this.mobileNumbers = mobileNumbers;
        this.addresses = addresses;
        this.familyMembers = familyMembers;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getNicNumber() {
        return nicNumber;
    }

    public List<String> getMobileNumbers() {
        return mobileNumbers;
    }

    public List<AddressResponse> getAddresses() {
        return addresses;
    }

    public List<FamilyMemberResponse> getFamilyMembers() {
        return familyMembers;
    }
}
