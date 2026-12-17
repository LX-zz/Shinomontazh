package ru.mirea.shinomontazh.backend.audit;

import java.util.List;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.criteria.Predicate;

@RestController
@RequestMapping("/api/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditRepository repository;
    public AuditController(AuditRepository repository){this.repository=repository;}
    public record AuditView(Long id, Integer actorId, String actorEmail, String eventType, String entityType,
        java.util.UUID entityId, String description, String correlationId, java.time.OffsetDateTime createdAt) {
        static AuditView from(AuditEvent e) { return new AuditView(e.getId(), e.getActorId(), e.getActorEmail(),
            e.getEventType(), e.getEntityType(), e.getEntityId(), e.getDescription(), e.getCorrelationId(), e.getCreatedAt()); }
    }
    public record AuditPage(List<AuditView> content, long totalElements, int totalPages, int number, int size) {}
    @GetMapping
    public AuditPage list(@RequestParam(defaultValue="0") int page,
                          @RequestParam(defaultValue="20") int size,
                          @RequestParam(required=false) String actor,
                          @RequestParam(required=false) String eventType,
                          @RequestParam(defaultValue="createdAt") String sortBy,
                          @RequestParam(defaultValue="desc") String direction) {
        if(page<0 || size<1 || size>100 || !java.util.Set.of("createdAt","eventType","actorEmail").contains(sortBy) || !(direction.equalsIgnoreCase("asc") || direction.equalsIgnoreCase("desc"))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Размер страницы 1–100");
        Specification<AuditEvent> spec=(root,q,cb)->{
            java.util.ArrayList<Predicate> p=new java.util.ArrayList<>();
            if(actor!=null && !actor.isBlank()) p.add(cb.like(cb.lower(root.get("actorEmail")),"%"+actor.toLowerCase().trim()+"%"));
            if(eventType!=null && !eventType.isBlank()) p.add(cb.equal(root.get("eventType"),eventType));
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<AuditEvent> result=repository.findAll(spec,PageRequest.of(page,size,Sort.by(Sort.Direction.fromString(direction),sortBy)));
        return new AuditPage(result.getContent().stream().map(AuditView::from).toList(),result.getTotalElements(),result.getTotalPages(),result.getNumber(),result.getSize());
    }
}
