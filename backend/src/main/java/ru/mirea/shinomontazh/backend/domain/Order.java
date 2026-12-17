package ru.mirea.shinomontazh.backend.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// Это сокращённый фрагмент сущности заказа
@Entity
// сообщает JPA, что класс представляет сущность базы данных
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId = UUID.randomUUID();
    @Column(name = "order_code", nullable = false, unique = true, length = 40)
    private String orderCode = "ORD-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    @Column(name = "car_brand", nullable = false, length = 40)
    private String carBrand;
    @Column(name = "car_number", nullable = false, length = 10)
    private String carNumber;
    @Column(name = "service_type", nullable = false, length = 20)
    private String serviceType;
    @Column(nullable = false, length = 20)
    private String status = "NEW";
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;
    @Column(name = "create_date", nullable = false)
    private LocalDateTime createDate = LocalDateTime.now();
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
    @Column(name = "client_id", nullable = false)
    private Integer clientId;
    @Column(nullable = false)
    private boolean priority = false;
    @Column(nullable = false)
    private boolean archived = false;
    @Version @Column(nullable = false)
    private Long version = 0L;
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_tags", joinColumns = @JoinColumn(name = "order_id"))
    @Column(name = "tag", nullable = false, length = 40)
    private Set<String> tags = new HashSet<>();

    protected Order() {}
    public Order(String carBrand, String carNumber, String serviceType,
                 BigDecimal price, Integer clientId, boolean priority) {
        updateFields(carBrand, carNumber, serviceType, "NEW", price, clientId, priority);
    }
    public void updateFields(String carBrand, String carNumber, String serviceType,
                             String status, BigDecimal price, Integer clientId, boolean priority) {
        this.carBrand = carBrand.trim();
        this.carNumber = carNumber.trim().toUpperCase();
        this.serviceType = serviceType.trim();
        this.status = status;
        this.price = price;
        this.clientId = clientId;
        this.priority = priority;
        this.updatedAt = LocalDateTime.now();
    }
    public void setOrderCode(String value) { this.orderCode = value; }
    public void setArchived(boolean value) { archived = value; updatedAt = LocalDateTime.now(); }
    public void setStatus(String value) { status = value; updatedAt = LocalDateTime.now(); }
    public void addTag(String tag) { tags.add(tag); updatedAt = LocalDateTime.now(); }
    public void removeTag(String tag) { tags.remove(tag); updatedAt = LocalDateTime.now(); }
    public Integer getId() { return id; }
    public UUID getPublicId() { return publicId; }
    public String getOrderCode() { return orderCode; }
    public String getCarBrand() { return carBrand; }
    public String getCarNumber() { return carNumber; }
    public String getServiceType() { return serviceType; }
    public String getStatus() { return status; }
    public BigDecimal getPrice() { return price; }
    public LocalDateTime getCreateDate() { return createDate; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Integer getClientId() { return clientId; }
    public boolean isPriority() { return priority; }
    public boolean isArchived() { return archived; }
    public Long getVersion() { return version; }
    public Set<String> getTags() { return tags; }
}
