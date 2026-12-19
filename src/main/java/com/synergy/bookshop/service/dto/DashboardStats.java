package com.synergy.bookshop.service.dto;

import java.math.BigDecimal;

public record DashboardStats(
        long booksTotal,
        long booksInStore,
        long booksAvailableNow,
        long ordersTotal,
        long purchasesCount,
        long openRentals,
        long overdueRentals,
        long remindersTotal,
        long unreadReminders,
        BigDecimal totalRevenue,
        BigDecimal salesRevenue,
        BigDecimal rentRevenue
) {
}
