package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.Book;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.domain.RentalPlan;
import com.synergy.bookshop.domain.User;
import com.synergy.bookshop.repo.BookRepository;
import com.synergy.bookshop.service.dto.OrderView;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import com.synergy.bookshop.service.dto.ReminderView;
import com.synergy.bookshop.support.MutableClock;
import com.synergy.bookshop.support.MutableClockConfig;
import com.synergy.bookshop.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(MutableClockConfig.class)
@Transactional
class ReminderServiceTest {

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

    private User reader;
    private Book book;

    @BeforeEach
    void setUp() {
        clock.setLocalDateTime(MutableClockConfig.DEFAULT_START);
        reader = authService.register("Иван Читатель", "reminder_reader", "reminder_reader@example.com", "reader123");
        book = TestData.availableBook(bookRepository, "Книга для напоминаний", "Автор", "Жанр", 2000,
                "800.00", "300.00", 5);
    }

    @Test
    void sendsThreeDayAndOneDayRemindersOnceWithoutDuplicates() {
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        LocalDateTime dueAt = rental.dueAt();

        // Сразу после оформления аренды напоминаний быть не должно.
        ReminderRunResult initial = reminderService.processReminders();
        assertThat(initial.checkedRentals()).isEqualTo(1);
        assertThat(initial.totalSent()).isZero();

        // За секунду до окна «за 3 дня» письмо ещё не отправляется.
        clock.setLocalDateTime(dueAt.minusDays(3).minusSeconds(1));
        assertThat(reminderService.processReminders().totalSent()).isZero();

        // Ровно за 3 дня — первое напоминание.
        clock.setLocalDateTime(dueAt.minusDays(3));
        ReminderRunResult threeDays = reminderService.processReminders();
        assertThat(threeDays.dueIn3Days()).isEqualTo(1);
        assertThat(threeDays.dueTomorrow()).isZero();
        assertThat(threeDays.overdue()).isZero();
        assertThat(threeDays.totalSent()).isEqualTo(1);

        // Повторный запуск не создаёт дубль.
        assertThat(reminderService.processReminders().totalSent()).isZero();

        // За сутки и одну секунду до срока — окно «за 1 день» ещё не наступило.
        clock.setLocalDateTime(dueAt.minusDays(1).minusSeconds(1));
        assertThat(reminderService.processReminders().totalSent()).isZero();

        // Ровно за сутки — второе напоминание.
        clock.setLocalDateTime(dueAt.minusDays(1));
        ReminderRunResult tomorrow = reminderService.processReminders();
        assertThat(tomorrow.dueTomorrow()).isEqualTo(1);
        assertThat(tomorrow.dueIn3Days()).isZero();
        assertThat(reminderService.processReminders().totalSent()).isZero();

        List<ReminderView> reminders = reminderService.findUserReminders(reader.getId());
        assertThat(reminders).hasSize(2);
        assertThat(reminders).extracting(ReminderView::type)
                .containsExactlyInAnyOrder(ReminderType.DUE_IN_3_DAYS, ReminderType.DUE_TOMORROW);
        assertThat(reminders).allMatch(ReminderView::delivered);
        assertThat(reminders).allMatch(reminder -> !reminder.read());
        assertThat(reminders).allMatch(reminder -> reminder.orderId().equals(rental.id()));
        assertThat(reminders).allMatch(reminder -> reminder.message().contains("Книга для напоминаний"));
        assertThat(reminderService.countUnreadForUser(reader.getId())).isEqualTo(2);
    }

    @Test
    void overdueTransitionRepeatsReminderAtMostOncePerDay() {
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        LocalDateTime dueAt = rental.dueAt();

        // Планировщик «проспал» окна до срока и запускается через час после истечения.
        clock.setLocalDateTime(dueAt.plusHours(1));
        ReminderRunResult first = reminderService.processReminders();
        assertThat(first.overdue()).isEqualTo(1);
        assertThat(first.dueIn3Days()).isZero();
        assertThat(first.dueTomorrow()).isZero();
        assertThat(orderService.getOrder(rental.id()).status()).isEqualTo(OrderStatus.OVERDUE);

        // В течение тех же суток повтор не отправляется.
        clock.setLocalDateTime(dueAt.plusHours(23));
        assertThat(reminderService.processReminders().totalSent()).isZero();
        assertThat(reminderService.findUserReminders(reader.getId())).hasSize(1);

        // Ровно через сутки после прошлого уведомления — повтор.
        clock.setLocalDateTime(dueAt.plusHours(25));
        ReminderRunResult second = reminderService.processReminders();
        assertThat(second.overdue()).isEqualTo(1);
        assertThat(second.totalSent()).isEqualTo(1);

        // И ещё через сутки — следующее.
        clock.setLocalDateTime(dueAt.plusHours(49));
        assertThat(reminderService.processReminders().overdue()).isEqualTo(1);

        List<ReminderView> reminders = reminderService.findUserReminders(reader.getId());
        assertThat(reminders).hasSize(3);
        assertThat(reminders).allMatch(reminder -> reminder.type() == ReminderType.OVERDUE);
        assertThat(reminders.get(0).message()).contains("Просрочка составляет");
        assertThat(reminders.get(0).read()).isFalse();
    }

    @Test
    void jumpingStraightToOneDayWindowSkipsThreeDayReminder() {
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.ONE_MONTH);
        LocalDateTime dueAt = rental.dueAt();

        clock.setLocalDateTime(dueAt.minusHours(12));
        ReminderRunResult result = reminderService.processReminders();
        assertThat(result.dueTomorrow()).isEqualTo(1);
        assertThat(result.dueIn3Days()).isZero();
        assertThat(result.totalSent()).isEqualTo(1);

        // Через час окно «за 1 день» всё ещё активно, но письмо уже отправлено.
        clock.setLocalDateTime(dueAt.minusHours(1));
        assertThat(reminderService.processReminders().totalSent()).isZero();

        List<ReminderView> reminders = reminderService.findUserReminders(reader.getId());
        assertThat(reminders).hasSize(1);
        assertThat(reminders.get(0).type()).isEqualTo(ReminderType.DUE_TOMORROW);
        assertThat(reminders.get(0).message()).contains("осталось менее суток");
    }

    @Test
    void returnedRentalGetsNoAutomaticRemindersAndManualReminderRules() {
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        LocalDateTime dueAt = rental.dueAt();

        // Ручное напоминание по активной аренде.
        ReminderView manual = reminderService.sendManualReminder(rental.id());
        assertThat(manual.type()).isEqualTo(ReminderType.MANUAL);
        assertThat(manual.delivered()).isTrue();
        assertThat(manual.read()).isFalse();
        assertThat(manual.message()).contains("Администратор книжного дома напоминает");
        assertThat(manual.userEmail()).isEqualTo("reminder_reader@example.com");

        // По покупке ручное напоминание отправить нельзя.
        OrderView purchase = orderService.purchase(reader.getId(), book.getId());
        assertThatThrownBy(() -> reminderService.sendManualReminder(purchase.id()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("только по активной или просроченной аренде");

        // После возврата аренда закрыта: ни ручных, ни автоматических напоминаний.
        orderService.returnBook(rental.id());
        assertThatThrownBy(() -> reminderService.sendManualReminder(rental.id()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("только по активной или просроченной аренде");

        clock.setLocalDateTime(dueAt.plusDays(1));
        ReminderRunResult result = reminderService.processReminders();
        assertThat(result.checkedRentals()).isZero();
        assertThat(result.totalSent()).isZero();

        assertThat(reminderService.findUserReminders(reader.getId())).hasSize(1);

        assertThatThrownBy(() -> reminderService.sendManualReminder(999_999L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Заказ не найден");
    }

    @Test
    void manualReminderMarksOverdueRentalAsOverdueAndUsesOverdueWording() {
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        LocalDateTime dueAt = rental.dueAt();

        clock.setLocalDateTime(dueAt.plusHours(2));
        ReminderView manual = reminderService.sendManualReminder(rental.id());

        assertThat(manual.message()).contains("срок аренды книги").contains("истёк");
        assertThat(orderService.getOrder(rental.id()).status()).isEqualTo(OrderStatus.OVERDUE);
    }

    @Test
    void readStateIsTrackedPerUserAndOnlyOwnerCanMarkRead() {
        OrderView rental = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        ReminderView first = reminderService.sendManualReminder(rental.id());
        ReminderView second = reminderService.sendManualReminder(rental.id());
        User other = authService.register("Другой Читатель", "other_reader", "other_reader@example.com", "reader123");

        assertThat(reminderService.countAll()).isEqualTo(2);
        assertThat(reminderService.countUnreadAll()).isEqualTo(2);
        assertThat(reminderService.countUnreadForUser(reader.getId())).isEqualTo(2);
        assertThat(reminderService.countUnreadForUser(other.getId())).isZero();
        assertThat(reminderService.findUserReminders(other.getId())).isEmpty();

        // Чужое уведомление отметить нельзя.
        assertThatThrownBy(() -> reminderService.markRead(first.id(), other.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("чужое уведомление");
        assertThatThrownBy(() -> reminderService.markRead(999_999L, reader.getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не найдено");

        reminderService.markRead(first.id(), reader.getId());
        assertThat(reminderService.countUnreadForUser(reader.getId())).isEqualTo(1);
        assertThat(reminderService.findUserReminders(reader.getId()))
                .filteredOn(reminder -> reminder.id().equals(first.id()))
                .singleElement()
                .satisfies(reminder -> assertThat(reminder.read()).isTrue());

        // Повторное отметки не меняет состояние и не падает.
        reminderService.markRead(first.id(), reader.getId());

        int updated = reminderService.markAllRead(reader.getId());
        assertThat(updated).isEqualTo(1);
        assertThat(reminderService.countUnreadForUser(reader.getId())).isZero();
        assertThat(reminderService.countUnreadAll()).isZero();
        assertThat(reminderService.findAllReminders())
                .filteredOn(reminder -> reminder.id().equals(second.id()))
                .singleElement()
                .satisfies(reminder -> assertThat(reminder.read()).isTrue());
    }

    @Test
    void sameUserCanRentSameBookTwiceAndBothRentalsAreTrackedSeparately() {
        OrderView first = orderService.rent(reader.getId(), book.getId(), RentalPlan.TWO_WEEKS);
        OrderView second = orderService.rent(reader.getId(), book.getId(), RentalPlan.THREE_MONTHS);

        clock.setLocalDateTime(first.dueAt().minusDays(3).plusMinutes(1));
        ReminderRunResult result = reminderService.processReminders();
        assertThat(result.checkedRentals()).isEqualTo(2);
        assertThat(result.dueIn3Days()).isEqualTo(1);
        assertThat(result.totalSent()).isEqualTo(1);

        List<ReminderView> reminders = reminderService.findUserReminders(reader.getId());
        assertThat(reminders).hasSize(1);
        assertThat(reminders.get(0).orderId()).isEqualTo(first.id());
        assertThat(reminders.get(0).orderId()).isNotEqualTo(second.id());
    }
}
