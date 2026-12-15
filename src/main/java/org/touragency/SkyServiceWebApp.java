package org.touragency;

import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.touragency.billing.Billing;
import org.touragency.exception.DataAccessException;
import org.touragency.exception.DuplicateSubscriptionException;
import org.touragency.exception.InsufficientFundsException;
import org.touragency.exception.InvalidEmailException;
import org.touragency.exception.InvalidSubscriptionException;
import org.touragency.exception.PromoCodeExpiredException;
import org.touragency.exception.SubscriptionNotFoundException;
import org.touragency.repository.SubscriptionRepository;
import org.touragency.service.impl.EmailNotificationService;
import org.touragency.web.SubscriptionController;

import java.util.Map;

public class SkyServiceWebApp {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(SkyServiceWebApp.class);

    public static void main(String[] args) {
        SubscriptionRepository repository =
                new SubscriptionRepository("jdbc:h2:./data/skyservice_db");
        repository.initDatabase();

        Billing billing = new Billing(new EmailNotificationService(), repository);
        SubscriptionController controller = new SubscriptionController(billing);

        Javalin app = Javalin.create();

        app.get("/api/subscriptions", controller::getAllSubscriptions);
        app.get("/api/subscriptions/vip", controller::getVipSubscriptions);
        app.post("/api/subscriptions", controller::create);
        app.post("/api/billing/deposit", controller::deposit);
        app.post("/api/billing/pay", controller::pay);

        app.exception(BadRequestResponse.class, (e, ctx) ->
                ctx.status(400).json(Map.of(
                        "error", "Проверьте формат JSON и типы полей"
                )));

        app.exception(InvalidSubscriptionException.class, (e, ctx) ->
                ctx.status(400).json(error(e, "Некорректные данные подписки")));

        app.exception(InvalidEmailException.class, (e, ctx) ->
                ctx.status(400).json(error(e, "Некорректный email")));

        app.exception(IllegalArgumentException.class, (e, ctx) ->
                ctx.status(400).json(error(e, "Некорректные данные запроса")));

        app.exception(InsufficientFundsException.class, (e, ctx) ->
                ctx.status(400).json(error(e, "Недостаточно средств")));

        app.exception(PromoCodeExpiredException.class, (e, ctx) ->
                ctx.status(400).json(error(e, "Срок действия промокода истёк")));

        app.exception(SubscriptionNotFoundException.class, (e, ctx) ->
                ctx.status(404).json(Map.of(
                        "error", "Подписка с указанным email не найдена"
                )));

        app.exception(DuplicateSubscriptionException.class, (e, ctx) ->
                ctx.status(409).json(Map.of(
                        "error", "Подписка с указанным email уже существует"
                )));

        app.exception(DataAccessException.class, (e, ctx) -> {
            LOGGER.error("Database operation failed", e);
            ctx.status(500).json(Map.of("error", "Ошибка базы данных"));
        });

        app.exception(Exception.class, (e, ctx) -> {
            LOGGER.error("Unexpected server error", e);
            ctx.status(500).json(Map.of("error", "Внутренняя ошибка сервера"));
        });

        app.start(8080);
    }

    private static Map<String, String> error(Exception exception, String fallback) {
        String message = exception.getMessage();
        return Map.of("error", message == null || message.isBlank() ? fallback : message);
    }
}