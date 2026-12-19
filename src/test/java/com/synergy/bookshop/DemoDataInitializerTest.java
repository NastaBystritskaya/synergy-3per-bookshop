package com.synergy.bookshop;

import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.domain.Role;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.BookOrderRepository;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.repo.UserRepository;
import com.synergy.bookshop.service.AuthService;
import com.synergy.bookshop.service.AvailabilityFilter;
import com.synergy.bookshop.service.BookService;
import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.service.SortField;
import com.synergy.bookshop.service.dto.ReminderView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Проверяет сценарий первого запуска с демо-наполнением: каталог, пользователи,
 * заказы и стартовые автоматические напоминания.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:bookshop-demo-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "bookshop.demo-data.enabled=true"
})
class DemoDataInitializerTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BookOrderRepository orderRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private BookService bookService;

    @Autowired
    private ReminderService reminderService;

    @Test
    void seedsCatalogAccountsOrdersAndInitialReminders() {
        assertThat(bookRepository.count()).isEqualTo(18);
        assertThat(userRepository.count()).isEqualTo(3);
        assertThat(orderRepository.count()).isEqualTo(8);

        User admin = authService.authenticate("admin", "admin123");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(authService.isAdmin(admin)).isTrue();

        User reader = authService.authenticate("reader@pereplet.ru", "reader123");
        assertThat(reader.getRole()).isEqualTo(Role.USER);
        User anna = authService.authenticate("anna", "anna123");
        assertThat(anna.getRole()).isEqualTo(Role.USER);

        // Читатель не видит снятую с продажи книгу, администратор видит все 18.
        assertThat(bookService.findCatalog(false, null, null, AvailabilityFilter.ALL, SortField.CATEGORY, true))
                .hasSize(17);
        assertThat(bookService.findCatalog(true, null, null, AvailabilityFilter.ALL, SortField.CATEGORY, true))
                .hasSize(18);
        assertThat(bookService.findCatalog(false, null, null, AvailabilityFilter.IN_STOCK, SortField.TITLE, true))
                .hasSize(15);

        List<ReminderView> reminders = reminderService.findAllReminders();
        assertThat(reminders).hasSize(4);
        Map<String, List<ReminderType>> byUser = reminders.stream()
                .collect(Collectors.groupingBy(ReminderView::userEmail,
                        Collectors.mapping(ReminderView::type, Collectors.toList())));
        assertThat(byUser.get("reader@pereplet.ru"))
                .containsExactlyInAnyOrder(ReminderType.DUE_IN_3_DAYS, ReminderType.DUE_TOMORROW, ReminderType.OVERDUE);
        assertThat(byUser.get("anna@example.com")).containsExactly(ReminderType.OVERDUE);
        assertThat(reminders).allMatch(ReminderView::delivered);
        assertThat(reminders).allMatch(reminder -> !reminder.read());
        assertThat(reminderService.countUnreadAll()).isEqualTo(4);

        // Повторный проход планировщика идемпотентен: дублей нет.
        assertThat(reminderService.processReminders().totalSent()).isZero();
        assertThat(reminderService.countAll()).isEqualTo(4);
    }
}
