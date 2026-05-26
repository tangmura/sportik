package ru.sportik.model;

import java.time.LocalDate;
import java.util.Objects;

public final class SportFacility {
    private final int registryNumber;
    private final String name;
    private final Region region;
    private final Address address;
    private final LocalDate registryDate;

    public SportFacility(int registryNumber, String name, Region region, Address address, LocalDate registryDate) {
        this.registryNumber = registryNumber;
        this.name = Objects.requireNonNull(name);
        this.region = Objects.requireNonNull(region);
        this.address = Objects.requireNonNull(address);
        this.registryDate = registryDate;
    }

    public int getRegistryNumber() {
        return registryNumber;
    }

    public String getName() {
        return name;
    }

    public Region getRegion() {
        return region;
    }

    public Address getAddress() {
        return address;
    }

    public LocalDate getRegistryDate() {
        return registryDate;
    }
}
