package org.touragency.ui;

import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.scene.control.Alert;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import org.touragency.billing.Billing;
import org.touragency.exception.*;
import org.touragency.model.CorporateSubscription;
import org.touragency.model.Option;
import org.touragency.model.Subscription;
import org.touragency.model.UserSubscription;

import java.util.function.Function;
import java.util.stream.Collectors;

public class MainController {
    private final Billing billing;
    private final MainView view;
    private final java.util.Set<String> paidEmails = new java.util.HashSet<>();

    public MainController(Billing billing, MainView view) {
        this.billing = billing;
        this.view = view;
    }

    public void initialize() {
        view.table.setItems(FXCollections.observableArrayList());
        TableColumn<Subscription, Number> number = new TableColumn<>("№");
        number.setPrefWidth(36);
        number.setMinWidth(36);
        number.setMaxWidth(36);
        number.setSortable(false);
        number.setCellValueFactory(cell -> new SimpleObjectProperty<>(0));
        number.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(Number value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : Integer.toString(getIndex() + 1));
            }
        });
        view.table.getColumns().add(number);
        addColumn("Email клиента", 170, Subscription::getEmail);
        addColumn("Телефон", 105, Subscription::getPhone);
        addColumn("Владелец / Компания", 160, Subscription::getOwnerName);
        addColumn("Тип", 95, sub -> sub instanceof CorporateSubscription
                ? "Корпоративная" : "Личная");
        addColumn("Тариф", 85, Subscription::getPlanName);
        TableColumn<Subscription, Double> price = addColumn("К оплате, руб.", 112, this::price);
        price.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Double amount, boolean empty) {
                super.updateItem(amount, empty);
                setText(empty ? null : amount == null ? "—" : String.format("%.2f", amount));
            }
        });
        addColumn("Подключённые опции", 170, sub -> sub.getOptions().isEmpty() ? "—"
                : sub.getOptions().stream().map(Option::getName).collect(Collectors.joining(", ")));

        TableColumn<Subscription, String> status = addColumn("Статус", 105,
                sub -> paidEmails.contains(sub.getEmail()) ? "Оплачено" : "Не оплачено");
        status.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setStyle(empty ? "" : "-fx-text-fill: " + ("Оплачено".equals(value) ? "#25805b" : "#c75555") + ";");
            }
        });

        view.type.getItems().setAll("USER", "CORPORATE");
        view.type.setValue("USER");
        view.plan.getItems().setAll("BASIC", "STANDARD", "PREMIUM");
        view.plan.setValue("STANDARD");
        view.licenses.disableProperty().bind(view.type.valueProperty().isNotEqualTo("CORPORATE"));
        view.table.getSelectionModel().selectedItemProperty().addListener((observable, old, selected) -> {
            if (selected != null) {
                view.paymentEmail.setText(selected.getEmail());
            }
        });

        view.register.setOnAction(event -> register());
        view.deposit.setOnAction(event -> deposit());
        view.pay.setOnAction(event -> pay());
        refresh();
        view.appendNotification("Панель оператора запущена. Статус оплаты отображается за текущий сеанс.");
    }

    private <T> TableColumn<Subscription, T> addColumn(
            String title, int width, Function<Subscription, T> value
    ) {
        var column = new TableColumn<Subscription, T>(title);
        column.setMinWidth(20);
        column.prefWidthProperty().bind(view.table.widthProperty().subtract(40).multiply(width / 1002.0));
        column.setCellValueFactory(cell -> new SimpleObjectProperty<>(value.apply(cell.getValue())));
        view.table.getColumns().add(column);
        return column;
    }

    private Double price(Subscription sub) {
        try {
            return sub.calculateBillingPrice();
        } catch (PromoCodeExpiredException e) {
            return null;
        }
    }

    private void register() {
        try {
            String owner = view.owner.getText().trim();
            double price = parseAmount(view.basePrice.getText());
            Subscription sub = "CORPORATE".equals(view.type.getValue())
                    ? new CorporateSubscription(owner, price, Integer.parseInt(view.licenses.getText().trim()))
                    : new UserSubscription(owner, price);
            sub.setPlanName(view.plan.getValue());
            view.options.forEach((checkbox, option) -> {
                if (checkbox.isSelected()) {
                    sub.addOption(option);
                }
            });
            String registeredEmail = view.email.getText().trim();
            billing.registerSubscription(registeredEmail, view.phone.getText().trim(), sub);
            view.appendNotification("Зарегистрирована подписка: " + registeredEmail);
            view.paymentEmail.setText(registeredEmail);
            view.email.clear();
            view.phone.clear();
            view.owner.clear();
            view.basePrice.setText("500");
            view.licenses.setText("1");
            view.type.setValue("USER");
            view.plan.setValue("STANDARD");
            view.options.keySet().forEach(checkbox -> checkbox.setSelected(false));
            refresh();
        } catch (NumberFormatException e) {
            view.showError("Введите число в поле стоимости и целое число в поле лицензий.");
        } catch (DuplicateSubscriptionException | InvalidSubscriptionException
                 | InvalidEmailException | IllegalArgumentException | DataAccessException e) {
            view.showError(e.getMessage());
        }
    }

    private void deposit() {
        try {
            String email = paymentEmail();
            double amount = parseAmount(view.depositAmount.getText());
            billing.deposit(email, amount);
            view.appendNotification(String.format("Пополнен баланс %s: %.2f руб.", email, amount));
            view.depositAmount.clear();
            view.showAlert(Alert.AlertType.INFORMATION, "Пополнение", "Баланс пополнен.");
        } catch (NumberFormatException e) {
            view.showError("Введите сумму пополнения числом.");
        } catch (SubscriptionNotFoundException | DataAccessException | IllegalArgumentException e) {
            view.showError(e.getMessage());
        }
    }

    private void pay() {
        try {
            String email = paymentEmail();
            double amount = billing.processPaymentByEmail(email);
            paidEmails.add(email);
            view.appendNotification(String.format("Оплата %s: списано %.2f руб.", email, amount));
            refresh();
            view.showAlert(Alert.AlertType.INFORMATION, "Оплата проведена",
                    String.format("Списано %.2f руб.%nПодтверждение выведено в журнал уведомлений.", amount));
        } catch (SubscriptionNotFoundException | PromoCodeExpiredException
                 | InsufficientFundsException | DataAccessException | IllegalArgumentException e) {
            view.showError(e.getMessage());
        }
    }

    private String paymentEmail() {
        String email = view.paymentEmail.getText().trim();
        if (email.isEmpty()) {
            Subscription selected = view.table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                throw new IllegalArgumentException("Выберите клиента в таблице или введите Email.");
            }
            return selected.getEmail();
        }
        return email;
    }

    private double parseAmount(String input) {
        return Double.parseDouble(input.trim().replace(',', '.'));
    }

    private void refresh() {
        try {
            view.table.getItems().setAll(billing.getAllSubscriptions());
            view.clients.setText("Активных клиентов: " + view.table.getItems().size());
            view.revenue.setText("Прогнозируемая выручка: —");
            view.revenue.setText(String.format("Прогнозируемая выручка: %.2f руб.",
                    billing.calculateTotalRevenue()));
        } catch (DataAccessException | IllegalStateException e) {
            view.showError(e.getMessage());
        }
    }
}

