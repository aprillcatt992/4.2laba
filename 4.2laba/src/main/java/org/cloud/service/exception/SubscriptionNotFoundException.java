package org.cloud.service.exception;

/**
 * Проверяемое исключение: подписки с таким email нет в базе.
 */
public class SubscriptionNotFoundException extends Exception {

    public SubscriptionNotFoundException(String message) {
        super(message);
    }
}