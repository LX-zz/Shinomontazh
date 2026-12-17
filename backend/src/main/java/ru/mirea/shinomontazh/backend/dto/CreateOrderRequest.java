package ru.mirea.shinomontazh.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateOrderRequest(
    // рекорд объект класса, который содержит поля для создания заказа, он автоматически создает конструктор, геттеры,сетеры 
    @NotBlank @Size(max=40) String carBrand,
    @NotBlank @Size(max=10) String carNumber,
    @NotBlank @Size(max=20) String serviceType,
    @NotNull @DecimalMin("0.00") @Digits(integer=8, fraction=2) BigDecimal price,
    @NotNull @Positive Integer clientId,
    Boolean priority
) {}
