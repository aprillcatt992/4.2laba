package org.cloud.service;

import net.datafaker.Faker;
import org.cloud.service.billing.CloudManager;
import org.cloud.service.exception.DuplicateSubscriptionException;
import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.exception.InvalidSubscriptionException;
import org.cloud.service.exception.SubscriptionNotFoundException;
import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;
import org.cloud.service.repository.CloudStorageRepository;
import org.cloud.service.service.impl.EmailNotification;
import org.cloud.service.service.impl.SmsNotification;

import java.util.List;
import java.util.Locale;

public class Main {

    private static final boolean GENERATE = true; // false — второй запуск (чтение из БД)
    private static final int USERS_COUNT = 30;

    public static void main(String[] args) {
        CloudStorageRepository repository = new CloudStorageRepository();
        repository.initDatabase();
        CloudManager billing = new CloudManager(new EmailNotification(), repository);

        if (GENERATE) {
            try {
                generateUsers(billing);
            } catch (DuplicateSubscriptionException | SubscriptionNotFoundException e) {
                System.out.println("[КРИТИЧЕСКАЯ ОШИБКА] " + e.getMessage());
            }
        } else {
            System.out.println("Генерация отключена. Читаем данные из файла ./data/cloudservice_db.mv.db");
        }

        System.out.println();
        System.out.println("Подписок в базе: " + billing.getDatabaseSize());
        System.out.printf("Суммарная стоимость всех подписок: %.2f%n", billing.calculateTotalRevenue());
        billing.countByTariff().forEach((t, c) -> System.out.println("Тариф " + t + " -> " + c + " клиентов"));

        List<CloudStorage> vip = billing.findVipClients(1500);
        System.out.println("VIP-клиентов (цена подписки >= 1500): " + vip.size());

        EmailNotification emailService = new EmailNotification();
        SmsNotification smsService = new SmsNotification();
        List<String> emails = repository.findAllEmails().stream().limit(10).toList();
        System.out.println();
        System.out.println("=== УВЕДОМЛЕНИЯ ПЕРВОЙ ДЕСЯТКИ КЛИЕНТОВ ===");
        for (String email : emails) {
            CloudStorage sub = repository.findByEmail(email).orElseThrow();
            String msg = "Напоминание о продлении подписки \"" + sub.getName() + "\"";
            emailService.sendNotification(email, msg);
            if (sub.getPhone() != null) {
                smsService.sendNotification(sub.getPhone(), msg);
            }
        }

        System.out.println();
        CloudManager.printGlobalStats();
    }

    private static void generateUsers(CloudManager billing)
            throws DuplicateSubscriptionException, SubscriptionNotFoundException {
        Faker faker = new Faker(new Locale("ru"));

        List<BackupOption> catalog = List.of(
                new BackupOption("Ежедневный бэкап", 50),
                new BackupOption("Почасовой бэкап", 120),
                new BackupOption("Еженедельный бэкап", 20));
        List<String> tariffs = List.of(
                UserCloudStorage.TARIFF_100GB,
                UserCloudStorage.TARIFF_512GB,
                UserCloudStorage.TARIFF_2TB);

        for (int i = 0; i < USERS_COUNT; i++) {
            String tariff = tariffs.get(faker.number().numberBetween(0, tariffs.size()));
            UserCloudStorage user = new UserCloudStorage(
                    "Подписка " + tariff, 500, tariff,
                    faker.name().fullName(), "+79" + faker.number().digits(9));
            for (BackupOption option : catalog) {
                if (faker.bool().bool()) {
                    user.addOption(option);
                }
            }
            try {
                billing.registerSubscription(faker.internet().emailAddress(), user);
            } catch (DuplicateSubscriptionException e) {
                System.out.println("[ОШИБКА] " + e.getMessage() + " — пропускаем");
            }
        }
        System.out.println("Сгенерировано и сохранено в БД: " + USERS_COUNT + " пользователей");

        // некорректный email — в базу не добавится
        try {
            billing.registerSubscription("не-email", new UserCloudStorage(
                    "Подписка 100GB", 500, UserCloudStorage.TARIFF_100GB, "Вася", null));
        } catch (InvalidEmailException | DuplicateSubscriptionException e) {
            System.out.println("[ОШИБКА] " + e.getMessage() + " — пользователь не добавлен в базу");
        }

        // корпоративная подписка
        CorporateCloudStorage corp = new CorporateCloudStorage(
                "Корпоративная 2TB", 500, CorporateCloudStorage.TARIFF_2TB, 5,
                "ООО «Облако»", "+74950001122");
        corp.addOption(new BackupOption("Ежедневный бэкап", 50));
        billing.registerSubscription("corp@business.ru", corp);

        // --- Демонстрация оплаты ---
        UserCloudStorage poor = new UserCloudStorage(
                "Подписка 512GB", 500, UserCloudStorage.TARIFF_512GB, "Бедный Клиент", "+79000000000");
        poor.addOption(new BackupOption("Почасовой бэкап", 120));
        poor.deposit(500); // цена 1120 > 500, но оплата теперь проходит без проверки баланса
        billing.registerSubscription("poor@mail.ru", poor);
        try {
            billing.processPaymentByEmail("poor@mail.ru");
        } catch (SubscriptionNotFoundException e) {
            System.out.println("[ОШИБКА] " + e.getMessage());
        }

        try {
            billing.processPaymentByEmail("unknown@mail.ru");
        } catch (SubscriptionNotFoundException e) {
            System.out.println("[ОШИБКА] " + e.getMessage());
        }

        try {
            new UserCloudStorage("Сломанная", -300, UserCloudStorage.TARIFF_100GB);
        } catch (InvalidSubscriptionException e) {
            System.out.println("[ОШИБКА] " + e.getMessage());
        }

        try {
            UserCloudStorage rich = new UserCloudStorage(
                    "Подписка 512GB", 500, UserCloudStorage.TARIFF_512GB, "Богатый Клиент", "+79001112233");
            rich.deposit(5000);
            billing.registerSubscription("rich@mail.ru", rich);
            billing.processPaymentByEmail("rich@mail.ru");
        } catch (Exception e) {
            System.out.println("[ОШИБКА] " + e.getMessage());
        }
    }
}