package com.synergy.bookshop.service;

public enum AvailabilityFilter {

    ALL("Все книги"),
    IN_STOCK("В наличии"),
    FOR_SALE("Можно купить"),
    FOR_RENT("Можно арендовать");

    private final String label;

    AvailabilityFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
