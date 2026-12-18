package org.cloud.service.model;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.cloud.service.exception.InvalidSubscriptionException;

import java.util.ArrayList;
import java.util.List;

/**
 * Абстрактная модель подписки облачного хранилища.
 * Каждый тип подписки (физическое / юридическое лицо) реализует
 * расчёт стоимости самостоятельно, поэтому метод calculateBillingPrice()
 * объявлен абстрактным.
 */
@Getter
@ToString
public abstract class CloudStorage {

    // Коэффициенты тарифов (вариант 17): 100GB +0%, 512GB +100%, 2TB +300%
    protected static final double COEF_100GB = 1.0;
    protected static final double COEF_512GB = 2.0;
    protected static final double COEF_2TB   = 4.0;

    public static final String TARIFF_100GB = "100GB";
    public static final String TARIFF_512GB = "512GB";
    public static final String TARIFF_2TB   = "2TB";

    private final String name;
    private final double basePrice;
    private final String tariff;
    private final String ownerName;
    private final String phone;

    /** Доступно наследникам напрямую — они считают стоимость с опциями сами. */
    protected final List<BackupOption> appliedOptions = new ArrayList<>();
    private double balance;

    /** Email владельца — проставляется при регистрации/загрузке из БД (для таблицы в UI). */
    @Setter
    private String email;

    /** Статус оплаты — нужен только для отображения в интерфейсе (не храним в БД). */
    @Setter
    private boolean paid = false;

    /** Цепочка конструкторов: короткий вариант без владельца и телефона. */
    public CloudStorage(String name, double basePrice, String tariff) {
        this(name, basePrice, tariff, null, null);
    }

    public CloudStorage(String name, double basePrice, String tariff, String ownerName, String phone) {
        if (name == null || name.isBlank()) {
            throw new InvalidSubscriptionException("Название подписки не может быть пустым");
        }
        if (basePrice <= 0) {
            throw new InvalidSubscriptionException("Базовая цена должна быть положительной: " + basePrice);
        }
        this.name = name;
        this.basePrice = basePrice;
        this.tariff = tariff;
        this.ownerName = ownerName;
        this.phone = phone;
    }

    /** Абстрактный расчёт итоговой стоимости — реализуется в наследниках. */
    public abstract double calculateBillingPrice();

    /** Подключение разовой опции резервного копирования. */
    public void addOption(BackupOption option) {
        if (option == null) {
            throw new InvalidSubscriptionException("Опция не может быть null");
        }
        appliedOptions.add(option);
    }

    /** Пополнение внутреннего баланса подписки. */
    public void deposit(double amount) {
        this.balance += amount;
    }

    /** Списание с внутреннего баланса подписки. */
    public void charge(double amount) {
        this.balance -= amount;
    }

    /**
     * Коэффициент тарифа. Для неизвестного тарифа бросается
     * InvalidSubscriptionException — в БД не может попасть мусор.
     */
    protected static double coefficientFor(String tariff) {
        return switch (tariff) {
            case TARIFF_100GB -> COEF_100GB;
            case TARIFF_512GB -> COEF_512GB;
            case TARIFF_2TB   -> COEF_2TB;
            default -> throw new InvalidSubscriptionException("Неизвестный тариф: " + tariff);
        };
    }
}