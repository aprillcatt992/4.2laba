package org.cloud.service.exception;

/**
 * Проверяемое исключение: подписка с таким email уже зарегистрирована.
 */
public class DuplicateSubscriptionException extends Exception {

    public DuplicateSubscriptionException(String message) {
        super(message);
    }
}