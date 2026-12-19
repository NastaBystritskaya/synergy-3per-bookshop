package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.RentalPlan;
import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.email.EmailGateway;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import com.synergy.bookshop.service.dto.ReminderView;
import com.synergy.bookshop.support.MutableClock;
import com.synergy.bookshop.support.MutableClockConfig;
import com.synergy.bookshop.support.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Если почтовый шлюз недоступен, напоминание всё равно сохраняется в БД
 * и остаётся доступным читателю в личном кабинете.
 */
@SpringBootTest
@Import({MutableClockConfig.class, ReminderDeliveryFailureTest.FailingMailConfig.class})
@Transactional
class ReminderDeliveryFailureTest {

    @TestConfiguration
    static class FailingMailConfig {
        @Bean
        @Primary
        EmailGateway failingEmailGateway() {
            return (recipientEmail, subject, body) -> {
                throw new IllegalStateException("SMTP-сервер недоступен");
            };
        }
    }

    @Autowired
    private ReminderService reminderService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuthService authService;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private MutableClock clock;

    @Test
    void reminderIsSavedAsNotDeliveredWhenEmailGatewayFails() {
        clock.setLocalDateTime(MutableClockConfig.DEFAULT_START);
        User reader = authService.register("Иван Читатель", "mail_reader", "mail_reader@example.com", "reader123");
        Book book = TestData.availableBook(bookRepository, "Книга", "Автор", "Жанр", 2000,
                "800.00", "300.00", 2);
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.ONE_MONTH);

        clock.setLocalDateTime(rental.dueAt().minusDays(3));
        ReminderRunResult result = reminderService.processReminders();
        assertThat(result.totalSent()).isEqualTo(1);

        List<ReminderView> reminders = reminderService.findUserReminders(reader.getId());
        assertThat(reminders).hasSize(1);
        ReminderView reminder = reminders.get(0);
        assertThat(reminder.type()).isEqualTo(ReminderType.DUE_IN_3_DAYS);
        assertThat(reminder.delivered()).isFalse();
        assertThat(reminder.read()).isFalse();
        assertThat(reminder.message()).contains("Книга");
    }
}
