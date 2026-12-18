package org.cloud.service;

import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;
import org.cloud.service.repository.CloudStorageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudStorageRepositoryTest {

    private CloudStorageRepository repository;

    // Каждому тесту — своя in-memory БД, иначе тесты делили бы одни и те же данные
    private static int dbCounter = 0;

    @BeforeEach
    void setUp() {
        dbCounter++;
        repository = new CloudStorageRepository(
                "jdbc:h2:mem:testdb" + dbCounter + ";DB_CLOSE_DELAY=-1");
        repository.initDatabase();
    }

    @Test
    void schemaIsReady() {
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void saveAndLoadUserWithOptions() {
        UserCloudStorage original = new UserCloudStorage(
                "Подписка 512GB", 500, UserCloudStorage.TARIFF_512GB,
                "Иван Петров", "+79001234567");
        original.addOption(new BackupOption("Ежедневный бэкап", 50));
        original.addOption(new BackupOption("Почасовой бэкап", 120));
        repository.save("ivan@mail.ru", original);

        UserCloudStorage loaded = (UserCloudStorage) repository
                .findByEmail("ivan@mail.ru").orElseThrow();
        assertEquals(500 * 2.0 + 50 + 120, loaded.calculateBillingPrice(), 0.001);
        assertEquals("Подписка 512GB", loaded.getName());
        assertEquals("Иван Петров", loaded.getOwnerName());
        assertEquals("+79001234567", loaded.getPhone());
        assertEquals(2, loaded.getAppliedOptions().size());
    }

    @Test
    void saveAndLoadCorporate() {
        CorporateCloudStorage original = new CorporateCloudStorage(
                "Корпоративная 2TB", 500, CorporateCloudStorage.TARIFF_2TB, 1,
                "Иван Иванов", null);
        repository.save("corp@business.ru", original);

        CorporateCloudStorage loaded = (CorporateCloudStorage) repository
                .findByEmail("corp@business.ru").orElseThrow();
        assertEquals(500 * 4.0, loaded.calculateBillingPrice(), 0.001);
        assertEquals("Иван Иванов", loaded.getOwnerName());
        assertEquals(1, repository.findAll().size());
    }

    @Test
    void findByEmailReturnsEmptyForUnknown() {
        assertTrue(repository.findByEmail("nobody@mail.ru").isEmpty());
    }

    @Test
    void findAllReturnsEverything() {
        repository.save("a@mail.ru", new UserCloudStorage("Подписка 100GB", 500,
                UserCloudStorage.TARIFF_100GB));
        repository.save("b@business.ru", new CorporateCloudStorage("Корпоративная 2TB", 500,
                CorporateCloudStorage.TARIFF_2TB, 5));
        assertEquals(2, repository.findAll().size());
    }
}