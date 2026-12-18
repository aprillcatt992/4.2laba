package org.cloud.service.exception;

/**
 * Непроверяемое исключение: некорректные данные подписки
 * (пустое название, базовая цена <= 0, количество лицензий < 1).
 */
public class InvalidSubscriptionException extends RuntimeException {

    public InvalidSubscriptionException(String message) {
        super(message);
    }
}