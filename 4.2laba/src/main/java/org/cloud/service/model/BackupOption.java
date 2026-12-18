package org.cloud.service.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

/**
 * Опция резервного копирования: название + фиксированная стоимость в рублях.
 */
@Getter
@ToString
@EqualsAndHashCode
public class BackupOption {

    private final String name;
    private double cost;

    public BackupOption(String name, double cost) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Название услуги не может быть пустым");
        }
        if (cost < 0) {
            throw new IllegalArgumentException("Стоимость не может быть отрицательной: " + cost);
        }
        this.name = name;
        this.cost = cost;
    }

    public void setCost(double cost) {
        if (cost < 0) {
            throw new IllegalArgumentException("Стоимость должна быть целым числом: " + cost);
        }
        this.cost = cost;
    }
}