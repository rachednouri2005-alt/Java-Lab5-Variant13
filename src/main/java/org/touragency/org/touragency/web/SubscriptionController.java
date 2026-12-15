package org.touragency.web;

import io.javalin.http.Context;
import org.touragency.billing.Billing;
import org.touragency.exception.DuplicateSubscriptionException;
import org.touragency.exception.InsufficientFundsException;
import org.touragency.exception.PromoCodeExpiredException;
import org.touragency.exception.SubscriptionNotFoundException;
import org.touragency.model.CorporateSubscription;
import org.touragency.model.Option;
import org.touragency.model.Subscription;
import org.touragency.model.UserSubscription;
import org.touragency.web.dto.CreateSubscriptionRequest;
import org.touragency.web.dto.PaymentRequest;

import java.util.Map;

public class SubscriptionController {

    private final Billing billing;

    public SubscriptionController(Billing billing) {
        this.billing = billing;
    }

    public void getAllSubscriptions(Context ctx) {
        ctx.status(200).json(billing.getAllSubscriptions());
    }

    public void getVipSubscriptions(Context ctx) {
        String minParam = ctx.queryParam("min");
        double min = 1000.0;

        if (minParam != null) {
            try {
                min = Double.parseDouble(minParam);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Параметр min должен быть числом"
                );
            }
        }

        if (!Double.isFinite(min) || min < 0) {
            throw new IllegalArgumentException(
                    "Параметр min должен быть конечным неотрицательным числом"
            );
        }

        ctx.status(200).json(billing.findVipClients(min));
    }

    public void create(Context ctx)
            throws DuplicateSubscriptionException, PromoCodeExpiredException {
        CreateSubscriptionRequest request =
                ctx.bodyAsClass(CreateSubscriptionRequest.class);
        String email = requireEmail(request.getEmail());

        Subscription subscription;
        if ("USER".equalsIgnoreCase(request.getType())) {
            subscription = new UserSubscription(
                    request.getOwnerName(),
                    request.getBasePrice()
            );
        } else if ("CORPORATE".equalsIgnoreCase(request.getType())) {
            subscription = new CorporateSubscription(
                    request.getOwnerName(),
                    request.getBasePrice(),
                    request.getLicensesCount()
            );
        } else {
            throw new IllegalArgumentException(
                    "Тип подписки должен быть USER или CORPORATE"
            );
        }

        if (request.getOptions() != null) {
            for (Option option : request.getOptions()) {
                if (option == null) {
                    throw new IllegalArgumentException(
                            "Список опций содержит пустой элемент"
                    );
                }
                subscription.addOption(option);
            }
        }

        double totalPrice = subscription.calculateBillingPrice();
        billing.registerSubscription(email, request.getPhone(), subscription);

        ctx.status(201).json(Map.of(
                "message", "Подписка успешно зарегистрирована",
                "email", email,
                "totalPrice", totalPrice
        ));
    }

    public void deposit(Context ctx) throws SubscriptionNotFoundException {
        DepositRequest request = ctx.bodyAsClass(DepositRequest.class);
        String email = requireEmail(request.email());

        billing.deposit(email, request.amount());

        ctx.status(200).json(Map.of(
                "message", "Баланс успешно пополнен",
                "email", email,
                "depositedAmount", request.amount()
        ));
    }

    public void pay(Context ctx)
            throws SubscriptionNotFoundException,
            PromoCodeExpiredException,
            InsufficientFundsException {
        PaymentRequest request = ctx.bodyAsClass(PaymentRequest.class);
        String email = requireEmail(request.getEmail());

        double amount = billing.processPaymentByEmail(email);

        ctx.status(200).json(Map.of(
                "status", "PAID",
                "message", "Оплата успешно проведена",
                "email", email,
                "chargedAmount", amount
        ));
    }

    private static String requireEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Укажите email");
        }
        return email.trim();
    }

    public record DepositRequest(String email, double amount) {
    }
}