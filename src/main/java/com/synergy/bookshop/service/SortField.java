package com.synergy.bookshop.service;

public enum SortField {

    CATEGORY("Категория"),
    AUTHOR("Автор"),
    YEAR("Год написания"),
    TITLE("Название"),
    PRICE("Цена");

    private final String label;

    SortField(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
