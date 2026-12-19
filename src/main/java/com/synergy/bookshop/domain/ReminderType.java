package com.synergy.bookshop.domain;

public enum ReminderType {

    DUE_IN_3_DAYS("За 3 дня до срока", "badge-blue"),
    DUE_TOMORROW("За 1 день до срока", "badge-warning"),
    OVERDUE("Просрочка возврата", "badge-danger"),
    MANUAL("Ручное напоминание", "badge-purple");

    private final String label;
    private final String cssClass;

    ReminderType(String label, String cssClass) {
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
