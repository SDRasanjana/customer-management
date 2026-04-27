package com.example.customermanagement.dto;

import java.time.LocalDate;

public class CustomerSummaryResponse {

    private final Long id;
    private final String name;
    private final LocalDate dateOfBirth;
    private final String nicNumber;

    public CustomerSummaryResponse(Long id, String name, LocalDate dateOfBirth, String nicNumber) {
        this.id = id;
        this.name = name;
        this.dateOfBirth = dateOfBirth;
        this.nicNumber = nicNumber;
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
}
