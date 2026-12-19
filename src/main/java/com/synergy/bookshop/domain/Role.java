package com.synergy.bookshop.domain;

public enum Role {

    USER("Читатель"),
    ADMIN("Администратор");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
