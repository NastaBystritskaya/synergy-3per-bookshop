package com.synergy.bookshop.domain;

public enum OrderStatus {

    COMPLETED("Выполнен", "badge-success"),
    ACTIVE("Активна", "badge-blue"),
    OVERDUE("Просрочена", "badge-danger"),
    RETURNED("Возвращена", "badge-muted");

    private final String label;
    private final String cssClass;

    OrderStatus(String label, String cssClass) {
        this.label = label;
        this.cssClass = cssClass;
    }

    public String getLabel() {
        return label;
    }

    public String getCssClass() {
        return cssClass;
    }

    public boolean isOpenRental() {
        return this == ACTIVE || this == OVERDUE;
    }
}
