package ru.sportik.model;

import java.util.Objects;

public final class Address {
    private final String fullAddress;

    public Address(String fullAddress) {
        this.fullAddress = Objects.requireNonNull(fullAddress).trim();
    }

    public String getFullAddress() {
        return fullAddress;
    }
}
