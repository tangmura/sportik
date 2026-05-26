package ru.sportik.model;

import java.util.Objects;

public final class Region {
    private final String name;

    public Region(String name) {
        this.name = Objects.requireNonNull(name).trim();
    }

    public String getName() {
        return name;
    }
}
