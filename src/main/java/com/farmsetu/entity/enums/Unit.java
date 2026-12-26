package com.farmsetu.entity.enums;

public enum Unit {
    KG("kg"),
    QUINTAL("quintal"),
    TONNE("tonne");

    private final String label;

    Unit(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
