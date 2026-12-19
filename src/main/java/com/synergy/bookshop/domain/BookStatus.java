package com.synergy.bookshop.domain;

/**
 * Жизненный цикл книги в магазине.
 */
public enum BookStatus {

    AVAILABLE("Доступна", "badge-success"),
    COMING_SOON("Скоро в продаже", "badge-warning"),
    DISCONTINUED("Снята с продажи", "badge-muted");

    private final String label;
    private final String cssClass;

    BookStatus(String label, String cssClass) {
        this.label = label;
        this.cssClass = cssClass;
    }

    public String getLabel() {
        return label;
    }

    public String getCssClass() {
        return cssClass;
    }
}
