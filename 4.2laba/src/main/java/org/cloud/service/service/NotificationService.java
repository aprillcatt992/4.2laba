package org.cloud.service.service;

/**
 * Контракт сервиса уведомлений: каким каналом — решает реализация.
 */
public interface NotificationService {

    void sendNotification(String contact, String message);
}