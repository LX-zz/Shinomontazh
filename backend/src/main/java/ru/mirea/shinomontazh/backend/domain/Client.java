package ru.mirea.shinomontazh.backend.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "clients")
public class Client {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "full_name", nullable = false, length = 50)
    private String fullName;
    @Column(nullable = false, unique = true, length = 15)
    private String phone;
    @Column(unique = true, length = 50)
    private String email;
    @Column(nullable = false)
    private boolean active = true;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Client() {}
    public Client(String fullName, String phone, String email) { update(fullName, phone, email); }
    public void update(String fullName, String phone, String email) {
        this.fullName = fullName.trim();
        this.phone = phone.trim();
        this.email = email == null || email.isBlank() ? null : email.trim().toLowerCase();
    }
    public void setActive(boolean active) { this.active = active; }
    public Integer getId() { return id; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
