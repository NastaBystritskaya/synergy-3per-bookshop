package com.synergy.bookshop.scheduler;

import com.synergy.bookshop.service.ReminderService;
import com.synergy.bookshop.service.dto.ReminderRunResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Фоновая проверка сроков аренды. По умолчанию запускается через 15 секунд после
 * старта и далее каждый час; интервалы настраиваются в application.yaml.
 */
@Component
@ConditionalOnProperty(name = "bookshop.reminders.enabled", havingValue = "true", matchIfMissing = true)
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService reminderService;

    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Scheduled(fixedDelayString = "${bookshop.reminders.fixed-delay:PT1H}",
            initialDelayString = "${bookshop.reminders.initial-delay:PT15S}")
    public void checkRentals() {
        try {
            ReminderRunResult result = reminderService.processReminders();
            if (result.totalSent() > 0) {
                log.info("Автоматическая проверка аренд завершена: {}", result.summary());
            }
        } catch (RuntimeException ex) {
            // Планировщик не должен «умирать» из-за разовой ошибки БД или почтового шлюза.
            log.error("Ошибка автоматической проверки сроков аренды", ex);
        }
    }
}
