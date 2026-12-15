package org.touragency.ui;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import org.touragency.model.Option;
import org.touragency.model.Subscription;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainView {
    final TableView<Subscription> table = new TableView<>();
    final TextField paymentEmail = new TextField();
    final TextField depositAmount = new TextField();
    final Button pay = new Button("Провести оплату");
    final Button deposit = new Button("Пополнить баланс");
    final TextField email = new TextField();
    final TextField phone = new TextField();
    final TextField owner = new TextField();
    final TextField basePrice = new TextField("500");
    final TextField licenses = new TextField("1");
    final ComboBox<String> type = new ComboBox<>();
    final ComboBox<String> plan = new ComboBox<>();
    final Map<CheckBox, Option> options = new LinkedHashMap<>();
    final Button register = new Button("Зарегистрировать");
    final Label clients = new Label("Активных клиентов: —");
    final Label revenue = new Label("Прогнозируемая выручка: —");
    final TextArea notifications = new TextArea();
    private final Stage stage;

    public MainView(Stage stage) {
        this.stage = stage;
        var title = new Label("Tour Agency — Панель оператора");
        title.getStyleClass().add("page-title");
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        paymentEmail.setPromptText("Email клиента");
        paymentEmail.setPrefWidth(200);
        depositAmount.setPromptText("Сумма, руб.");
        depositAmount.setPrefWidth(90);
        deposit.getStyleClass().add("deposit-button");
        pay.getStyleClass().add("pay-button");
        var header = new HBox(8, title, spacer, paymentEmail, depositAmount, deposit, pay);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(16, 8, 16, 8));
        table.setPlaceholder(new Label("Подписок пока нет"));
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.setFixedCellSize(26);

        var formTitle = new Label("Новая подписка");
        formTitle.getStyleClass().add("form-title");
        var form = new VBox(9, formTitle, field("Email клиента", email), field("Телефон", phone),
                field("Имя владельца / Компания", owner), field("Тип подписки", type),
                field("Тарифный план", plan), field("Базовая стоимость (руб.)", basePrice),
                field("Количество лицензий", licenses));
        email.setPromptText("user@example.com");
        phone.setPromptText("+79990000000");
        owner.setPromptText("Иван Иванов");
        var optionTitle = new Label("Дополнительные опции:");
        optionTitle.getStyleClass().add("field-label");
        form.getChildren().add(optionTitle);
        addOption(form, "Travel Insurance", 1500);
        addOption(form, "Airport Transfer", 2000);
        addOption(form, "Premium Support", 1000);
        register.setMaxWidth(Double.MAX_VALUE);
        register.getStyleClass().add("register-button");
        form.getChildren().add(register);
        form.setPadding(new Insets(14));
        form.getStyleClass().add("registration-form");
        var formPane = new ScrollPane(form);
        formPane.setFitToWidth(true);
        formPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        formPane.setPrefWidth(280);
        formPane.setMinWidth(260);
        formPane.getStyleClass().add("form-scroll");
        var content = new HBox(10, table, formPane);
        HBox.setHgrow(table, Priority.ALWAYS);
        table.setMinWidth(0);
        var stats = new HBox(24, clients, revenue);
        stats.getStyleClass().add("statistics");
        stats.setPadding(new Insets(10));
        notifications.setEditable(false);
        notifications.setWrapText(true);
        notifications.setPrefRowCount(3);
        notifications.setPrefHeight(76);
        notifications.setMinHeight(65);
        var logTitle = new Label("Журнал уведомлений");
        logTitle.getStyleClass().add("field-label");
        var footer = new VBox(9, stats, logTitle, notifications);
        footer.setPadding(new Insets(10, 0, 0, 0));
        var root = new BorderPane(content, header, null, footer, null);
        root.setPadding(new Insets(0, 10, 10, 10));
        var scene = new Scene(root, 1440, 820);
        scene.getStylesheets().add(MainView.class.getResource("/operator.css").toExternalForm());
        stage.setTitle("Tour Agency — Управление подписками");
        stage.setScene(scene);
        stage.setMinWidth(1100);
        stage.setMinHeight(720);
    }
    private VBox field(String name, Control control) {
        var label = new Label(name);
        label.getStyleClass().add("field-label");
        label.setLabelFor(control);
        control.setMaxWidth(Double.MAX_VALUE);
        return new VBox(4, label, control);
    }
    private void addOption(VBox form, String name, int price) {
        var checkbox = new CheckBox(name + " (+" + price + " руб.)");
        options.put(checkbox, new Option(name, price));
        form.getChildren().add(checkbox);
    }
    public void appendNotification(String message) {
        Runnable append = () -> {
            String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));
            notifications.appendText("[" + time + "] " + message + System.lineSeparator());
            notifications.setScrollTop(Double.MAX_VALUE);
        };
        if (Platform.isFxApplicationThread()) append.run(); else Platform.runLater(append);
    }
    public void showError(String message) {
        appendNotification("Ошибка: " + message);
        showAlert(Alert.AlertType.ERROR, "Ошибка", message);
    }
    void showAlert(Alert.AlertType type, String title, String message) {
        var alert = new Alert(type);
        alert.initOwner(stage);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

