package ru.mirea.shinomontazh.android.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class BusinessModels {

    public static class Order {
        public int id;
        public String publicId;
        public String orderCode;
        public String carBrand;
        public String carNumber;
        public String serviceType;
        public String status;
        public BigDecimal price;
        public String createDate;
        public int clientId;
        public boolean priority;
        public boolean archived;
        public String urgency;
        public long version;
        public List<String> tags;
    }

    public static class OrderPage {
        public List<Order> content;
        public long totalElements;
        public int totalPages;
        public int number;
        public int size;
        public boolean first;
        public boolean last;
    }

    public static class Client {
        public int id;
        public String fullName;
        public String phone;
        public String email;
        public boolean active;
    }

    public static class Summary {
        public long total;
        public long active;
        public long archived;
        public long priority;
        public BigDecimal averagePrice;
        public BigDecimal totalRevenue;
        public Map<String, Long> byStatus;
        public Map<String, Long> byUrgency;
        public Map<String, Long> byClient;
    }
}
