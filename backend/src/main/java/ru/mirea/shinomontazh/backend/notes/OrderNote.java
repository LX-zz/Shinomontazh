package ru.mirea.shinomontazh.backend.notes;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="order_notes")
public class OrderNote {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(name="order_id",nullable=false) private Integer orderId;
    @Column(name="author_user_id") private Integer authorUserId;
    @Column(name="author_email",nullable=false,length=255) private String authorEmail;
    @Column(nullable=false,length=2000) private String body;
    @Column(nullable=false) private boolean pinned;
    @Column(name="created_at",nullable=false) private LocalDateTime createdAt=LocalDateTime.now();
    @Column(name="updated_at",nullable=false) private LocalDateTime updatedAt=LocalDateTime.now();
    protected OrderNote(){}
    public OrderNote(Integer orderId,Integer authorUserId,String authorEmail,String body,boolean pinned){
        this.orderId=orderId;this.authorUserId=authorUserId;this.authorEmail=authorEmail;
        this.body=body.trim();this.pinned=pinned;
    }
    public void update(String body,boolean pinned){this.body=body.trim();this.pinned=pinned;this.updatedAt=LocalDateTime.now();}
    public Long getId(){return id;}
    public Integer getOrderId(){return orderId;}
    public Integer getAuthorUserId(){return authorUserId;}
    public String getAuthorEmail(){return authorEmail;}
    public String getBody(){return body;}
    public boolean isPinned(){return pinned;}
    public LocalDateTime getCreatedAt(){return createdAt;}
    public LocalDateTime getUpdatedAt(){return updatedAt;}
}
