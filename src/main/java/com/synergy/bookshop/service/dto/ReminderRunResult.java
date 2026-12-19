package com.synergy.bookshop.service.dto;

/**
 * Итог одного запуска планировщика напоминаний.
 */
public record ReminderRunResult(
        int checkedRentals,
        int dueIn3Days,
        int dueTomorrow,
        int overdue,
        int manual
) {

    public int totalSent() {
        return dueIn3Days + dueTomorrow + overdue + manual;
    }

    public String summary() {
        return "Проверено аренд: " + checkedRentals
                + ", отправлено напоминаний: " + totalSent()
                + " (за 3 дня — " + dueIn3Days
                + ", за 1 день — " + dueTomorrow
                + ", просрочка — " + overdue + ")";
    }
}
