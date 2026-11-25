package ru.mirea.shinomontazh.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import ru.mirea.shinomontazh.backend.domain.Order;

public record OrderView(
    Integer id, UUID publicId, String orderCode,
    String carBrand, String carNumber, String serviceType, String status,
    BigDecimal price, LocalDateTime createDate, LocalDateTime updatedAt,
    Integer clientId, boolean priority, boolean archived,
    String urgency, Long version, List<String> tags
) {
    public static String urgencyOf(Order order) {
        if (order.isPriority() && ("NEW".equals(order.getStatus()) || "IN_PROGRESS".equals(order.getStatus()))) return "HIGH";
        if ("IN_PROGRESS".equals(order.getStatus()) || order.isPriority()) return "MEDIUM";
        return "LOW";
    }
    public static OrderView from(Order o) {
        return new OrderView(o.getId(), o.getPublicId(), o.getOrderCode(),
            o.getCarBrand(), o.getCarNumber(), o.getServiceType(), o.getStatus(),
            o.getPrice(), o.getCreateDate(), o.getUpdatedAt(), o.getClientId(),
            o.isPriority(), o.isArchived(), urgencyOf(o), o.getVersion(),
            o.getTags().stream().sorted().toList());
    }
}
