package org.cloud.service.ui;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.cloud.service.billing.CloudManager;
import org.cloud.service.exception.DuplicateSubscriptionException;
import org.cloud.service.exception.InvalidEmailException;
import org.cloud.service.exception.InvalidSubscriptionException;
import org.cloud.service.exception.SubscriptionNotFoundException;
import org.cloud.service.model.BackupOption;
import org.cloud.service.model.CloudStorage;
import org.cloud.service.model.CorporateCloudStorage;
import org.cloud.service.model.UserCloudStorage;

import java.util.stream.Collectors;

public class MainController {

    @FXML
    private TableView<CloudStorage> subscriptionTable;
    @FXML
    private TableColumn<CloudStorage, Number> indexColumn;
    @FXML
    private TableColumn<CloudStorage, String> emailColumn;
    @FXML
    private TableColumn<CloudStorage, String> phoneColumn;
    @FXML
    private TableColumn<CloudStorage, String> ownerColumn;
    @FXML
    private TableColumn<CloudStorage, String> typeColumn;
    @FXML
    private TableColumn<CloudStorage, String> tariffColumn;
    @FXML
    private TableColumn<CloudStorage, Number> priceColumn;
    @FXML
    private TableColumn<CloudStorage, String> optionsColumn;
    @FXML
    private TableColumn<CloudStorage, String> statusColumn;

    @FXML
    private TextField payEmailField;
    @FXML
    private TextField emailField;
    @FXML
    private TextField phoneField;
    @FXML
    private TextField ownerField;
    @FXML
    private TextField licensesField;
    @FXML
    private ComboBox<String> typeCombo;
    @FXML
    private ComboBox<String> planCombo;
    @FXML
    private CheckBox dailyCheck;
    @FXML
    private CheckBox hourlyCheck;
    @FXML
    private CheckBox weeklyCheck;
    @FXML
    private Label totalLabel;
    @FXML
    private Label vipLabel;
    @FXML
    private Label revenueLabel;
    @FXML
    private Label tariffLabel;

    private CloudManager billing;

    public void setBilling(CloudManager billing) {
        this.billing = billing;
        refreshData();
    }

    @FXML
    public void initialize() {
        indexColumn.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(subscriptionTable.getItems().indexOf(cellData.getValue()) + 1));
        emailColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(nullSafe(cellData.getValue().getEmail())));
        phoneColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(nullSafe(cellData.getValue().getPhone())));
        ownerColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(nullSafe(cellData.getValue().getOwnerName())));
        typeColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue() instanceof CorporateCloudStorage
                        ? "Корпоративная" : "Персональная"));
        tariffColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().getTariff()));
        priceColumn.setCellValueFactory(cellData ->
                new ReadOnlyObjectWrapper<>(cellData.getValue().calculateBillingPrice()));
        optionsColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().getAppliedOptions().stream()
                        .map(BackupOption::getName)
                        .collect(Collectors.joining(", "))));
        statusColumn.setCellValueFactory(cellData ->
                new ReadOnlyStringWrapper(cellData.getValue().isPaid() ? "Оплачено" : "Не оплачено"));

        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if ("Оплачено".equals(item)) {
                        setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: red;");
                    }
                }
            }
        });

        typeCombo.getItems().setAll("Физическое лицо", "Юридическое лицо");
        typeCombo.getSelectionModel().selectFirst();
        planCombo.getItems().setAll(CloudStorage.TARIFF_100GB,
                CloudStorage.TARIFF_512GB, CloudStorage.TARIFF_2TB);
        planCombo.getSelectionModel().selectFirst();

        licensesField.setDisable(true);
        typeCombo.valueProperty().addListener((observable, oldValue, newValue) ->
                licensesField.setDisable(!"Юридическое лицо".equals(newValue)));
    }

    /** Регистрация новой подписки (статус "Не оплачено"). */
    @FXML
    void handleRegister() {
        try {
            String email = textOrBlank(emailField).toLowerCase();
            String owner = textOrBlank(ownerField);
            String phone = textOrBlank(phoneField);
            String tariff = planCombo.getValue();

            CloudStorage subscription;
            if ("Юридическое лицо".equals(typeCombo.getValue())) {
                int licenses = Integer.parseInt(textOrBlank(licensesField));
                subscription = new CorporateCloudStorage("Корпоративная подписка " + tariff,
                        500, tariff, licenses, owner, phone);
            } else {
                subscription = new UserCloudStorage("Подписка " + tariff,
                        500, tariff, owner, phone);
            }

            if (dailyCheck.isSelected()) {
                subscription.addOption(new BackupOption("Ежедневный бэкап", 50));
            }
            if (hourlyCheck.isSelected()) {
                subscription.addOption(new BackupOption("Почасовой бэкап", 120));
            }
            if (weeklyCheck.isSelected()) {
                subscription.addOption(new BackupOption("Еженедельный бэкап", 20));
            }

            subscription.setPaid(false);
            billing.registerSubscription(email, subscription);
            clearForm();
            refreshData();
        } catch (NumberFormatException e) {
            showAlert("Ошибка ввода", "Количество лицензий должно быть целым числом.");
        } catch (InvalidEmailException | InvalidSubscriptionException | DuplicateSubscriptionException e) {
            showAlert("Ошибка регистрации", e.getMessage());
        }
    }

    /** Оплата подписки: без проверки баланса, сразу "Оплачено". */
    @FXML
    void handlePay() {
        try {
            String email = textOrBlank(payEmailField);
            if (email.isEmpty()) {
                CloudStorage selected = subscriptionTable.getSelectionModel().getSelectedItem();
                if (selected == null || selected.getEmail() == null) {
                    showAlert("Оплата", "Введите email в поле оплаты или выберите строку в таблице.");
                    return;
                }
                email = selected.getEmail();
            }
            billing.processPaymentByEmail(email.toLowerCase());
            payEmailField.clear();
            refreshData();
        } catch (SubscriptionNotFoundException e) {
            showAlert("Ошибка оплаты", e.getMessage());
        }
    }

    private void refreshData() {
        if (billing == null) {
            return;
        }
        subscriptionTable.setItems(FXCollections.observableArrayList(billing.getAllSubscriptions()));
        subscriptionTable.refresh();
        totalLabel.setText("Подписок в базе: " + billing.getDatabaseSize());
        vipLabel.setText("VIP-клиентов (от 10000): " + billing.findVipClients(10_000).size());
        revenueLabel.setText(String.format("Суммарная выручка: %.2f руб.", billing.calculateTotalRevenue()));
        tariffLabel.setText(billing.countByTariff().entrySet().stream()
                .map(entry -> entry.getKey() + " → " + entry.getValue() + " шт.")
                .collect(Collectors.joining("   ")));
    }

    private void clearForm() {
        emailField.clear();
        phoneField.clear();
        ownerField.clear();
        licensesField.clear();
        dailyCheck.setSelected(false);
        hourlyCheck.setSelected(false);
        weeklyCheck.setSelected(false);
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private static String textOrBlank(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}