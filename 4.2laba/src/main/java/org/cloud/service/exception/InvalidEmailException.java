package org.cloud.service.exception;

/**
 * Непроверяемое исключение: email не прошёл валидацию.
 */
public class InvalidEmailException extends RuntimeException {

    public InvalidEmailException(String message) {
        super(message);
    }
}