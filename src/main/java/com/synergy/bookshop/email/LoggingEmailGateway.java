package com.synergy.bookshop.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Демо-шлюз: фиксирует письмо в логе приложения. Уведомление при этом
 * сохраняется в БД и отображается пользователю в личном кабинете.
 */
@Component
public class LoggingEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailGateway.class);

    @Override
    public boolean send(String recipientEmail, String subject, String body) {
        log.info("[EMAIL:DEMO] Кому: {} | Тема: {} | Текст: {}", recipientEmail, subject, body);
        return true;
    }
}
