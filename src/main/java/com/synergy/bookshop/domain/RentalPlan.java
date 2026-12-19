package com.synergy.bookshop.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Тарифы аренды. Базовая цена аренды в карточке книги — стоимость одного месяца,
 * остальные тарифы рассчитываются от неё.
 */
public enum RentalPlan {

    TWO_WEEKS("2 недели", 14, new BigDecimal("0.60")),
    ONE_MONTH("1 месяц", 30, new BigDecimal("1.00")),
    THREE_MONTHS("3 месяца", 90, new BigDecimal("2.50"));

    private final String label;
    private final int days;
    private final BigDecimal multiplier;

    RentalPlan(String label, int days, BigDecimal multiplier) {
        this.label = label;
        this.days = days;
        this.multiplier = multiplier;
    }

    public String getLabel() {
        return label;
    }

    public int getDays() {
        return days;
    }

    public BigDecimal getMultiplier() {
        return multiplier;
    }

    /**
     * Стоимость аренды по тарифу, округлённая до копеек.
     */
    public BigDecimal priceFor(BigDecimal monthlyRentalPrice) {
        if (monthlyRentalPrice == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return monthlyRentalPrice.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }

    public String getDescription() {
        return switch (this) {
            case TWO_WEEKS -> "14 дней · 60% от месячной аренды";
            case ONE_MONTH -> "30 дней · базовый тариф";
            case THREE_MONTHS -> "90 дней · выгоднее на 17%";
        };
    }
}
