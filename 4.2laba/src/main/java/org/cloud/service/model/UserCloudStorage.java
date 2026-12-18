package org.cloud.service.model;

import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * Подписка физического лица: цена = базовая × коэффициент тарифа + опции.
 */
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class UserCloudStorage extends CloudStorage {

    public UserCloudStorage(String name, double basePrice, String tariff) {
        super(name, basePrice, tariff);
    }

    public UserCloudStorage(String name, double basePrice, String tariff, String ownerName, String phone) {
        super(name, basePrice, tariff, ownerName, phone);
    }

    @Override
    public double calculateBillingPrice() {
        double optionsSum = 0;
        for (BackupOption option : appliedOptions) {
            optionsSum += option.getCost();
        }
        return getBasePrice() * coefficientFor(getTariff()) + optionsSum;
    }
}