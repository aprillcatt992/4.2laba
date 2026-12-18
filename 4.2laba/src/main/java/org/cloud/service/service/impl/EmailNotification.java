package org.cloud.service.service.impl;

import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.service.NotificationService;

/**
 * Отправка чеков на почту; контакт должен быть корректным email-адресом.
 */
public class EmailNotification implements NotificationService {

    @Override
    public void sendNotification(String contact, String message) {
        if (contact == null || !contact.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new InvalidEmailException("Некорректный email: \"" + contact + "\"");
        }
        System.out.println("[EMAIL] На адрес " + contact + " отправлено письмо: " + message);
    }
}