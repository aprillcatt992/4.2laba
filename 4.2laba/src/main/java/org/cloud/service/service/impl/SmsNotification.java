package org.cloud.service.service.impl;

import org.cloud.service.service.NotificationService;

/**
 * Отправка чеков по SMS; контакт должен быть номером телефона
 * (+7... или 8..., не короче 11 знаков).
 */
public class SmsNotification implements NotificationService {

    @Override
    public void sendNotification(String contact, String message) {
        if (contact == null) {
            throw new IllegalArgumentException("Номер телефона не может быть null");
        }
        String cleaned = contact.replaceAll("[\\s()\\-]", "");
        if (!(cleaned.startsWith("+7") || cleaned.startsWith("8")) || cleaned.length() < 12) {
            throw new IllegalArgumentException("Некорректный номер телефона: \"" + contact + "\"");
        }
        System.out.println("[SMS] На номер " + contact + " отправлено сообщение: " + message);
    }
}