package ru.mirea.shinomontazh.backend.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record UpdateOrderRequest(
    @NotBlank @Size(max=40) String carBrand,
    @NotBlank @Size(max=10) String carNumber,
    @NotBlank @Size(max=20) String serviceType,
    @NotBlank @Pattern(regexp="NEW|IN_PROGRESS|DONE|CANCELLED") String status,
    @NotNull @DecimalMin("0.00") @Digits(integer=8, fraction=2) BigDecimal price,
    @NotNull @Positive Integer clientId,
    Boolean priority,
    @NotNull @PositiveOrZero Long version
) {}
