package org.cloud.service.exception;

/**
 * Обертка для технических ошибок JDBC (SQLException).
 * Непроверяемое — чтобы не загромождать сигнатуры бизнес-методов.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}