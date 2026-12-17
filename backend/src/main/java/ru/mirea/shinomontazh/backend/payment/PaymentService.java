package ru.mirea.shinomontazh.backend.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentService {
    private static final String API = "https://api.yookassa.ru/v3/payments";

    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10)).build();

    private final String shopId;
    private final String secret;
    private final String returnUrl;

    public PaymentService(
        JdbcTemplate db,
        ObjectMapper json,
        @Value("${YOOKASSA_SHOP_ID:}") String shopId,
        @Value("${YOOKASSA_SECRET_KEY:}") String secret,
        @Value("${YOOKASSA_RETURN_URL:http://localhost:8083}") String returnUrl
    ) {
        this.db = db;
        this.json = json;
        this.shopId = shopId;
        this.secret = secret;
        this.returnUrl = returnUrl;
    }

    @Transactional
    public PaymentController.PaymentView status(UUID uuid, Authentication auth) {
        requireLogin(auth);
        OrderRow order = order(uuid, false);
        PaymentRow p = latest(order.id());

        return p == null
            ? new PaymentController.PaymentView(
                "not_created", null, null, order.price())
            : view(refresh(p));
    }

    @Transactional
    public PaymentController.PaymentView create(UUID uuid, Authentication auth) {
        requireLogin(auth);

        if (auth.getAuthorities().stream().noneMatch(a ->
            a.getAuthority().equals("ROLE_ADMIN") ||
            a.getAuthority().equals("ROLE_USER"))) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN, "Нет прав на оплату");
        }

        testOnly();

        OrderRow order = order(uuid, true);

        if (order.archived()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Заказ в архиве");
        }

        if (order.price() == null || order.price().signum() <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Сумма должна быть больше нуля");
        }

        PaymentRow p = latest(order.id());

        if (p != null) {
            p = refresh(p);

            if (!p.status().equals("canceled")) {
                if (p.amount().compareTo(order.price()) != 0) {
                    throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Цена заказа изменилась после создания платежа");
                }

                return view(p);
            }
        }

        Integer count = db.queryForObject(
            "SELECT count(*) FROM public.order_payments WHERE order_id=?",
            Integer.class,
            order.id()
        );

        String key = UUID.nameUUIDFromBytes(
            (uuid + ":" + (count + 1))
                .getBytes(StandardCharsets.UTF_8)
        ).toString();

        Map<String, Object> body = Map.of(
            "amount", Map.of(
                "value", order.price().setScale(2).toPlainString(),
                "currency", "RUB"
            ),
            "capture", true,
            "confirmation", Map.of(
                "type", "redirect",
                "return_url", returnUrl
            ),
            "description", "Тестовая оплата заказа " + order.code()

            // Здесь мы передаём ЮKassa сумму, валюту, способ подтверждения и описание заказа
        );

        JsonNode result = request("POST", API, body, key);

// Отправляем запрос на официальный API:
// пользователь оплачивает и дальше джава получает стоимость и предеает в постгресс ,джава отправляет пост в юкасса ,открывается платежная страница,джава проверяет статус чрез апи

        String paymentId = required(result, "id");
        String status = required(result, "status");
        String url = result.path("confirmation")
            .path("confirmation_url").asText(null);

        db.update("""
            INSERT INTO public.order_payments
                (order_id, provider_payment_id, idempotence_key,
                amount, status, confirmation_url)
            VALUES (?, ?, CAST(? AS uuid), ?, ?, ?)
            """,
            order.id(), paymentId, key,
            order.price(), status, url
        );

        return new PaymentController.PaymentView(
            status, paymentId, url, order.price());
    }

    private OrderRow order(UUID uuid, boolean lock) {
        String sql = """
            SELECT id, price, archived, order_code
            FROM public.orders WHERE public_id=?
            """ + (lock ? " FOR UPDATE" : "");

        List<OrderRow> rows = db.query(
            sql,
            ps -> ps.setObject(1, uuid),
            (rs, n) -> new OrderRow(
                rs.getInt("id"),
                rs.getBigDecimal("price"),
                rs.getBoolean("archived"),
                rs.getString("order_code")
            )
        );

        if (rows.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Заказ не найден");
        }

        return rows.get(0);
    }

    private PaymentRow latest(int id) {
        List<PaymentRow> rows = db.query("""
            SELECT id, provider_payment_id, amount,
                   status, confirmation_url
            FROM public.order_payments
            WHERE order_id=?
            ORDER BY id DESC LIMIT 1
            """,
            (rs, n) -> new PaymentRow(
                rs.getLong("id"),
                rs.getString("provider_payment_id"),
                rs.getBigDecimal("amount"),
                rs.getString("status"),
                rs.getString("confirmation_url")
            ),
            id
        );

        return rows.isEmpty() ? null : rows.get(0);
    }

    private PaymentRow refresh(PaymentRow p) {
        if (!p.status().equals("pending") &&
            !p.status().equals("waiting_for_capture")) {
            return p;
        }

        testOnly();

        String status = required(
            request("GET", API + "/" + p.paymentId(), null, null),
            "status"
        );

        if (!status.equals(p.status())) {
            db.update("""
                UPDATE public.order_payments
                SET status=?, updated_at=now()
                WHERE id=?
                """,
                status, p.id()
            );
        }

        return new PaymentRow(
            p.id(), p.paymentId(), p.amount(), status, p.url()
        );
    }

    private PaymentController.PaymentView view(PaymentRow p) {
        return new PaymentController.PaymentView(
            p.status(),
            p.paymentId(),
            p.status().equals("pending") ? p.url() : null,
            p.amount()
        );
    }

    private JsonNode request(
        String method, String url, Object body, String key
    ) {
        try {
            String credentials = Base64.getEncoder().encodeToString(
                (shopId + ":" + secret).getBytes(StandardCharsets.UTF_8)
            );

            HttpRequest.Builder builder = HttpRequest
                .newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Basic " + credentials)
                .header("Accept", "application/json");

            if (method.equals("POST")) {
                builder.header("Content-Type", "application/json")
                    .header("Idempotence-Key", key)
                    .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(body)
                    ));
            } else {
                builder.GET();
            }

            HttpResponse<String> response = http.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200 ||
                response.statusCode() >= 300) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "ЮKassa: HTTP " + response.statusCode()
                );
            }

            return json.readTree(response.body());

        } catch (ResponseStatusException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Запрос к ЮKassa прерван", e
            );
        } catch (Exception e) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Ошибка соединения с ЮKassa", e
            );
        }
    }

    private static String required(JsonNode response, String key) {
        String value = response.path(key).asText("");

        if (value.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Неполный ответ ЮKassa"
            );
        }

        return value;
    }

    private void testOnly() {
        if (shopId.isBlank() || !secret.startsWith("test_")) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Нужен тестовый ключ ЮKassa"
            );
        }
    }

    private static void requireLogin(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Нужна авторизация"
            );
        }
    }

    private record OrderRow(
        int id, BigDecimal price, boolean archived, String code
    ) {}

    private record PaymentRow(
        long id, String paymentId, BigDecimal amount,
        String status, String url
    ) {}
}
