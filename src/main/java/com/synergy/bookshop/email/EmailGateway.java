package com.synergy.bookshop.email;

/**
 * Абстракция отправки писем. В учебном проекте используется демо-реализация,
 * которая пишет письма в журнал приложения; для реальной отправки достаточно
 * заменить её на SMTP-реализацию, не меняя сервис напоминаний.
 */
public interface EmailGateway {

    /**
     * @return true, если письмо принято к отправке
     */
    boolean send(String recipientEmail, String subject, String body);
}
