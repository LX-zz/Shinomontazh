package ru.mirea.shinomontazh.backend.payment;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders/uuid/{uuid}/payment")
public class PaymentController {
    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @GetMapping
    public PaymentView status(@PathVariable UUID uuid, Authentication auth) {
        return service.status(uuid, auth);
    }

    @PostMapping
    // принимает запрос   на создание платежа
    public PaymentView create(@PathVariable UUID uuid, Authentication auth) {
        // пафвариэбл принимает юид заказа из адреса запроса
        // аунтефикация содержит информацию об пользователе, который делает запрос
        return service.create(uuid, auth);
        // вывзывает метод создания платежа в сервисе
    }

    public record PaymentView(
        String status,
        String paymentId,
        String confirmationUrl,
        BigDecimal amount
    ) {}
}
