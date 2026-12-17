package ru.mirea.shinomontazh.backend.audit;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="actor_id") private Integer actorId;
    @Column(name="actor_email", length=255) private String actorEmail;
    @Column(name="event_type", nullable=false, length=60) private String eventType;
    @Column(name="entity_type", nullable=false, length=60) private String entityType;
    @Column(name="entity_id") private UUID entityId;
    @Column(nullable=false, length=500) private String description;
    @Column(name="correlation_id", length=80) private String correlationId;
    @Column(name="created_at", nullable=false) private OffsetDateTime createdAt = OffsetDateTime.now(ZoneOffset.UTC);
    protected AuditEvent() {}
    public AuditEvent(Integer actorId, String actorEmail, String eventType,
                      String entityType, UUID entityId, String description, String correlationId) {
        this.actorId=actorId; this.actorEmail=actorEmail; this.eventType=eventType;
        this.entityType=entityType; this.entityId=entityId;
        this.description=description.length()>500 ? description.substring(0,500) : description;
        this.correlationId=correlationId;
    }
    public Long getId(){return id;}
    public Integer getActorId(){return actorId;}
    public String getActorEmail(){return actorEmail;}
    public String getEventType(){return eventType;}
    public String getEntityType(){return entityType;}
    public UUID getEntityId(){return entityId;}
    public String getDescription(){return description;}
    public String getCorrelationId(){return correlationId;}
    public OffsetDateTime getCreatedAt(){return createdAt;}
}
