package org.cloud.service;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.cloud.service.billing.CloudManager;
import org.cloud.service.repository.CloudStorageRepository;
import org.cloud.service.service.impl.EmailNotification;
import org.cloud.service.ui.MainController;

/**
 * Точка входа оконного приложения (ЛР4, часть 2 — графический интерфейс).
 * Жизненный цикл JavaFX: init() выполняется ДО открытия окна
 * (тут поднимаем БД и собираем сервисный слой), start() рисует окно.
 */
public class CloudServiceApp extends Application {

    private CloudManager billing;

    /** Выполняется до открытия окна: подключение к БД и сборка сервисов. */
    @Override
    public void init() {
        CloudStorageRepository repository = new CloudStorageRepository();
        repository.initDatabase();
        this.billing = new CloudManager(new EmailNotification(), repository);
    }

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/main_view.fxml"));
        Parent root = loader.load();

        // Внедряем сервисный слой в контроллер после загрузки FXML
        MainController controller = loader.getController();
        controller.setBilling(billing);

        primaryStage.setTitle("Облачное хранилище — ЛР4 (часть 2)");
        primaryStage.setScene(new Scene(root, 1100, 600));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}