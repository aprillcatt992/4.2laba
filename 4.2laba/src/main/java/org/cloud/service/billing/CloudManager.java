package org.cloud.service.billing;

import org.cloud.service.exception.DuplicateSubscriptionException;
import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.exception.SubscriptionNotFoundException;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.repository.CloudStorageRepository;
import org.cloud.service.service.NotificationService;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class CloudManager {

    private static int totalOrdersCount = 0;
    private static double totalRevenue = 0.0;

    private final NotificationService notificationService;
    private final CloudStorageRepository repository;

    /** Email-адреса, по которым оплата уже прошла (в рамках запуска приложения). */
    private final Set<String> paidEmails = new HashSet<>();

    public CloudManager(NotificationService notificationService, CloudStorageRepository repository) {
        if (notificationService == null || repository == null) {
            throw new IllegalArgumentException("Зависимости CloudManager не могут быть null");
        }
        this.notificationService = notificationService;
        this.repository = repository;
    }

    /**
     * Регистрация новой подписки: статус "Не оплачено", в выручку не идёт.
     */
    public void registerSubscription(String email, CloudStorage subscription)
            throws InvalidEmailException, DuplicateSubscriptionException {
        if (!isValidEmail(email)) {
            throw new InvalidEmailException("Некорректный формат email: \"" + email + "\"");
        }
        if (repository.findByEmail(email).isPresent()) {
            throw new DuplicateSubscriptionException("Подписка с email " + email + " уже существует");
        }
        subscription.setEmail(email);
        subscription.setPaid(false); // по умолчанию не оплачено
        repository.save(email, subscription);
        System.out.println("[РЕГИСТРАЦИЯ] Подписка \"" + subscription.getName()
                + "\" зарегистрирована для " + email);
    }

    /**
     * Оплата подписки по email: БЕЗ проверки баланса.
     * Просто помечаем как оплаченную, сохраняем и отправляем чек.
     */
    public void processPaymentByEmail(String email) throws SubscriptionNotFoundException {
        CloudStorage subscription = repository.findByEmail(email)
                .orElseThrow(() -> new SubscriptionNotFoundException("Подписка с email " + email + " не найдена"));

        double price = subscription.calculateBillingPrice();

        // Не проверяем баланс — считаем, что деньги всегда есть.
        subscription.setPaid(true);
        repository.save(email, subscription);

        totalOrdersCount++;
        totalRevenue += price;
        paidEmails.add(email.toLowerCase());

        String receipt = "Оплачена подписка \"" + subscription.getName()
                + "\" (тариф " + subscription.getTariff() + "). Сумма: " + price + " руб.";
        notificationService.sendNotification(email, receipt);
    }

    /** Все подписки из базы с проставленным статусом оплаты (для TableView). */
    public List<CloudStorage> getAllSubscriptions() {
        List<CloudStorage> list = repository.findAll();
        for (CloudStorage sub : list) {
            if (sub.getEmail() != null && paidEmails.contains(sub.getEmail().toLowerCase())) {
                sub.setPaid(true);
            }
        }
        return list;
    }

    public int getDatabaseSize() {
        return repository.findAll().size();
    }

    public List<CloudStorage> findVipClients(double minPrice) {
        return repository.findAll().stream()
                .filter(sub -> sub.calculateBillingPrice() >= minPrice)
                .sorted(Comparator.comparingDouble(CloudStorage::calculateBillingPrice).reversed())
                .collect(Collectors.toList());
    }

    /**
     * Суммарная выручка: только по оплаченным подпискам.
     * Неоплаченные в выручку не идут.
     */
    public double calculateTotalRevenue() {
        return repository.findAll().stream()
                .filter(sub -> sub.getEmail() != null
                        && paidEmails.contains(sub.getEmail().toLowerCase()))
                .mapToDouble(CloudStorage::calculateBillingPrice)
                .sum();
    }

    public double calculateTotalRevenue(Collection<CloudStorage> subscriptions) {
        return subscriptions.stream()
                .filter(CloudStorage::isPaid)
                .mapToDouble(CloudStorage::calculateBillingPrice)
                .sum();
    }

    public Map<String, Long> countByTariff() {
        return countByTariff(repository.findAll());
    }

    public Map<String, Long> countByTariff(Collection<CloudStorage> subscriptions) {
        return subscriptions.stream()
                .collect(Collectors.groupingBy(CloudStorage::getTariff, Collectors.counting()));
    }

    public static void printGlobalStats() {
        System.out.println("=== ГЛОБАЛЬНАЯ СТАТИСТИКА ===");
        System.out.println("Всего оплат: " + totalOrdersCount);
        System.out.printf("Суммарная выручка: %.2f руб.%n", totalRevenue);
    }

    private static boolean isValidEmail(String email) {
        return email != null && email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }
}