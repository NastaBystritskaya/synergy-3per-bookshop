package com.synergy.bookshop.domain;

public enum OrderType {

    PURCHASE("Покупка"),
    RENT("Аренда");

    private final String label;

    OrderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
