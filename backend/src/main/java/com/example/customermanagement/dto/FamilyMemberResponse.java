package com.example.customermanagement.dto;

public class FamilyMemberResponse {

    private final Long id;
    private final String name;
    private final String nicNumber;

    public FamilyMemberResponse(Long id, String name, String nicNumber) {
        this.id = id;
        this.name = name;
        this.nicNumber = nicNumber;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getNicNumber() {
        return nicNumber;
    }
}
