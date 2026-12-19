package com.synergy.bookshop.service.dto;

import com.synergy.bookshop.domain.BookOrder;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.RentalPlan;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Безопасное представление заказа для UI (без ленивых JPA-связей).
 */
public record OrderView(
        Long id,
        Long userId,
        String userName,
        String userEmail,
        Long bookId,
        String bookTitle,
        String bookAuthor,
        String bookCategory,
        OrderType type,
        OrderStatus status,
        RentalPlan rentalPlan,
        BigDecimal amount,
        LocalDateTime createdAt,
        LocalDateTime dueAt,
        LocalDateTime returnedAt
) {

    public static OrderView from(BookOrder order) {
        return new OrderView(
                order.getId(),
                order.getUser().getId(),
                order.getUser().getFullName(),
                order.getUser().getEmail(),
                order.getBook().getId(),
                order.getBook().getTitle(),
                order.getBook().getAuthor(),
                order.getBook().getCategory(),
                order.getType(),
                order.getStatus(),
                order.getRentalPlan(),
                order.getUnitPrice(),
                order.getCreatedAt(),
                order.getDueAt(),
                order.getReturnedAt()
        );
    }

    public boolean isOpenRental() {
        return type == OrderType.RENT && status.isOpenRental();
    }
}
