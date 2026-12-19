package com.synergy.bookshop.service;

/**
 * Ожидаемая ошибка бизнес-логики с сообщением для пользователя.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
