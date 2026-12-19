package com.synergy.bookshop.service;

import com.synergy.bookshop.domain.BookOrder;
import com.synergy.bookshop.domain.OrderStatus;
import com.synergy.bookshop.domain.OrderType;
import com.synergy.bookshop.domain.Reminder;
import com.synergy.bookshop.domain.ReminderType;
import com.synergy.bookshop.email.EmailGateway;
import com.synergy.bookshop.repo.BookOrderRepository;
import com.synergy.bookshop.repo.ReminderRepository;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import com.synergy.bookshop.service.dto.ReminderView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Напоминания об окончании срока аренды.
 *
 * Алгоритм обработки одной открытой аренды:
 *  - за 3 суток и более до срока — письмо «за 3 дня» (один раз);
 *  - менее чем за сутки до срока — письмо «за 1 день» (один раз);
 *  - после наступления срока — статус OVERDUE и письмо о просрочке,
 *    затем повтор не чаще одного раза в сутки.
 */
@Service
public class ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.forLanguageTag("ru"));

    private final BookOrderRepository orderRepository;
    private final ReminderRepository reminderRepository;
    private final EmailGateway emailGateway;
    private final Clock clock;

    public ReminderService(BookOrderRepository orderRepository, ReminderRepository reminderRepository,
                           EmailGateway emailGateway, Clock clock) {
        this.orderRepository = orderRepository;
        this.reminderRepository = reminderRepository;
        this.emailGateway = emailGateway;
        this.clock = clock;
    }

    /**
     * Один проход планировщика по всем активным и просроченным арендам.
     * Метод идемпотентен: повторный запуск не создаёт дублей, пока не наступил
     * следующий порог или следующие сутки просрочки.
     */
    @Transactional
    public ReminderRunResult processReminders() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<BookOrder> openRentals = orderRepository.findByTypeAndStatusInWithDetails(
                OrderType.RENT, List.of(OrderStatus.ACTIVE, OrderStatus.OVERDUE));

        int dueIn3Days = 0;
        int dueTomorrow = 0;
        int overdue = 0;

        for (BookOrder order : openRentals) {
            LocalDateTime dueAt = order.getDueAt();
            if (dueAt == null) {
                continue;
            }
            if (!now.isBefore(dueAt)) {
                // Срок истёк: переводим аренду в просроченную и напоминаем не чаще раза в сутки.
                order.setStatus(OrderStatus.OVERDUE);
                LocalDateTime lastOverdue = order.getLastOverdueReminderAt();
                if (lastOverdue == null || !now.isBefore(lastOverdue.plusDays(1))) {
                    createReminder(order, ReminderType.OVERDUE, buildOverdueMessage(order, now), now);
                    order.setLastOverdueReminderAt(now);
                    overdue++;
                }
                continue;
            }

            // Срок ещё не истёк. Если статус был просрочен (например, срок продлили) — возвращаем ACTIVE.
            if (order.getStatus() == OrderStatus.OVERDUE) {
                order.setStatus(OrderStatus.ACTIVE);
            }
            if (!now.isBefore(dueAt.minusDays(1))) {
                if (!order.isReminder1DaySent()) {
                    createReminder(order, ReminderType.DUE_TOMORROW, buildTomorrowMessage(order), now);
                    order.setReminder1DaySent(true);
                    // Окно «за 3 дня» уже позади — не шлём два письма подряд, если планировщик был недоступен.
                    order.setReminder3DaysSent(true);
                    dueTomorrow++;
                }
            } else if (!now.isBefore(dueAt.minusDays(3))) {
                if (!order.isReminder3DaysSent()) {
                    createReminder(order, ReminderType.DUE_IN_3_DAYS, buildThreeDaysMessage(order), now);
                    order.setReminder3DaysSent(true);
                    dueIn3Days++;
                }
            }
        }
        orderRepository.flush();
        ReminderRunResult result = new ReminderRunResult(openRentals.size(), dueIn3Days, dueTomorrow, overdue, 0);
        if (result.totalSent() > 0) {
            log.info("Планировщик напоминаний: {}", result.summary());
        }
        return result;
    }

    /**
     * Ручное напоминание от администратора по конкретной открытой аренде.
     */
    @Transactional
    public ReminderView sendManualReminder(Long orderId) {
        BookOrder order = orderRepository.findByIdWithDetails(orderId)
                .orElseThrow(() -> new BusinessException("Заказ не найден."));
        if (order.getType() != OrderType.RENT || !order.getStatus().isOpenRental()) {
            throw new BusinessException("Напоминание можно отправить только по активной или просроченной аренде.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (order.getDueAt() != null && !now.isBefore(order.getDueAt())) {
            order.setStatus(OrderStatus.OVERDUE);
        }
        Reminder reminder = createReminder(order, ReminderType.MANUAL, buildManualMessage(order, now), now);
        orderRepository.flush();
        return ReminderView.from(reminder);
    }

    @Transactional(readOnly = true)
    public List<ReminderView> findUserReminders(Long userId) {
        return reminderRepository.findByUserIdWithDetails(userId).stream()
                .map(ReminderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReminderView> findAllReminders() {
        return reminderRepository.findAllWithDetails().stream()
                .map(ReminderView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnreadForUser(Long userId) {
        return reminderRepository.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional(readOnly = true)
    public long countAll() {
        return reminderRepository.count();
    }

    @Transactional(readOnly = true)
    public long countUnreadAll() {
        return reminderRepository.countByReadAtIsNull();
    }

    @Transactional
    public void markRead(Long reminderId, Long userId) {
        Reminder reminder = reminderRepository.findByIdWithDetails(reminderId)
                .orElseThrow(() -> new BusinessException("Уведомление не найдено."));
        if (!reminder.getUser().getId().equals(userId)) {
            throw new BusinessException("Нельзя отметить чужое уведомление.");
        }
        if (!reminder.isRead()) {
            reminder.setReadAt(LocalDateTime.now(clock));
            reminderRepository.save(reminder);
        }
    }

    @Transactional
    public int markAllRead(Long userId) {
        return reminderRepository.markAllReadForUser(userId, LocalDateTime.now(clock));
    }

    private Reminder createReminder(BookOrder order, ReminderType type, String message, LocalDateTime now) {
        boolean delivered;
        try {
            delivered = emailGateway.send(order.getUser().getEmail(), subjectFor(order, type), message);
        } catch (RuntimeException ex) {
            log.error("Не удалось отправить письмо по заказу №{}: {}", order.getId(), ex.getMessage());
            delivered = false;
        }
        Reminder reminder = new Reminder();
        reminder.setUser(order.getUser());
        reminder.setOrder(order);
        reminder.setType(type);
        reminder.setMessage(message);
        reminder.setCreatedAt(now);
        reminder.setDelivered(delivered);
        return reminderRepository.save(reminder);
    }

    private String subjectFor(BookOrder order, ReminderType type) {
        String prefix = switch (type) {
            case DUE_IN_3_DAYS -> "Срок аренды истекает через 3 дня";
            case DUE_TOMORROW -> "Срок аренды истекает менее чем через сутки";
            case OVERDUE -> "Просрочен возврат книги";
            case MANUAL -> "Напоминание о сроке аренды";
        };
        return prefix + ": «" + order.getBook().getTitle() + "»";
    }

    private String buildThreeDaysMessage(BookOrder order) {
        return "Здравствуйте, " + order.getUser().getFullName() + "! Срок аренды книги «"
                + order.getBook().getTitle() + "» (" + order.getBook().getAuthor()
                + ") истекает " + format(order.getDueAt()) + ". Осталось 3 дня — пожалуйста, "
                + "спланируйте возврат заранее.";
    }

    private String buildTomorrowMessage(BookOrder order) {
        return "Здравствуйте, " + order.getUser().getFullName() + "! Напоминаем, что срок аренды книги «"
                + order.getBook().getTitle() + "» (" + order.getBook().getAuthor()
                + ") истекает " + format(order.getDueAt()) + " — осталось менее суток. "
                + "Пожалуйста, верните книгу в срок.";
    }

    private String buildOverdueMessage(BookOrder order, LocalDateTime now) {
        long hours = Math.max(1, ChronoUnit.HOURS.between(order.getDueAt(), now));
        long days = (hours + 23) / 24;
        return "Здравствуйте, " + order.getUser().getFullName() + "! Срок аренды книги «"
                + order.getBook().getTitle() + "» (" + order.getBook().getAuthor()
                + ") истёк " + format(order.getDueAt()) + ". Просрочка составляет " + days
                + " дн. Пожалуйста, верните книгу как можно скорее.";
    }

    private String buildManualMessage(BookOrder order, LocalDateTime now) {
        if (order.getDueAt() != null && !now.isBefore(order.getDueAt())) {
            return "Здравствуйте, " + order.getUser().getFullName() + "! Администратор книжного дома напоминает, "
                    + "что срок аренды книги «" + order.getBook().getTitle() + "» истёк "
                    + format(order.getDueAt()) + ". Пожалуйста, верните книгу в ближайшее время.";
        }
        return "Здравствуйте, " + order.getUser().getFullName() + "! Администратор книжного дома напоминает, "
                + "что срок аренды книги «" + order.getBook().getTitle() + "» истекает "
                + format(order.getDueAt()) + ". Пожалуйста, верните книгу в срок.";
    }

    private String format(LocalDateTime dateTime) {
        return dateTime == null ? "—" : DATE_FORMAT.format(dateTime);
    }
}
