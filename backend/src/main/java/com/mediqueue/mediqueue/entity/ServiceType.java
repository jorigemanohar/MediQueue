package com.mediqueue.mediqueue.entity;

public enum ServiceType {
    LABORATORY("Laboratory", "L"),
    PHARMACY("Pharmacy", "P");

    private final String label;
    private final String tokenPrefix;

    ServiceType(String label, String tokenPrefix) {
        this.label = label;
        this.tokenPrefix = tokenPrefix;
    }

    public String label() {
        return label;
    }

    public String tokenPrefix() {
        return tokenPrefix;
    }
}
