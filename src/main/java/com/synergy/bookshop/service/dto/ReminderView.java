package com.synergy.bookshop.service.dto;

import com.synergy.bookshop.domain.Reminder;
import com.synergy.bookshop.domain.ReminderType;

import java.time.LocalDateTime;

public record ReminderView(
        Long id,
        Long userId,
        String userName,
        String userEmail,
        Long orderId,
        Long bookId,
        String bookTitle,
        String bookAuthor,
        ReminderType type,
        String message,
        LocalDateTime createdAt,
        boolean read,
        boolean delivered
) {

    public static ReminderView from(Reminder reminder) {
        return new ReminderView(
                reminder.getId(),
                reminder.getUser().getId(),
                reminder.getUser().getFullName(),
                reminder.getUser().getEmail(),
                reminder.getOrder().getId(),
                reminder.getOrder().getBook().getId(),
                reminder.getOrder().getBook().getTitle(),
                reminder.getOrder().getBook().getAuthor(),
                reminder.getType(),
                reminder.getMessage(),
                reminder.getCreatedAt(),
                reminder.isRead(),
                reminder.isDelivered()
        );
    }
}
