package ru.mirea.shinomontazh.backend.notes;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;
import ru.mirea.shinomontazh.backend.domain.Order;
import ru.mirea.shinomontazh.backend.repository.OrderRepository;

@RestController
@RequestMapping("/api/orders/uuid/{uuid}/notes")
public class OrderNoteController {
    public record NoteRequest(@NotBlank @Size(max=2000) String body, boolean pinned){}
    public record NoteView(Long id, Integer orderId, Integer authorUserId, String authorEmail,
        String body, boolean pinned, java.time.LocalDateTime createdAt, java.time.LocalDateTime updatedAt) {
        static NoteView from(OrderNote n) { return new NoteView(n.getId(), n.getOrderId(), n.getAuthorUserId(),
            n.getAuthorEmail(), n.getBody(), n.isPinned(), n.getCreatedAt(), n.getUpdatedAt()); }
    }
    private final NoteService service;
    public OrderNoteController(NoteService service){this.service=service;}
    @GetMapping public List<NoteView> list(@PathVariable UUID uuid){return service.list(uuid);}
    @PostMapping @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public NoteView add(@PathVariable UUID uuid,@Valid @RequestBody NoteRequest req,Authentication auth){return service.add(uuid,req,auth);}
    @PutMapping("/{noteId}") @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public NoteView update(@PathVariable UUID uuid,@PathVariable Long noteId,@Valid @RequestBody NoteRequest req,Authentication auth){
        return service.update(uuid,noteId,req,auth);
    }
    @DeleteMapping("/{noteId}") @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public void delete(@PathVariable UUID uuid,@PathVariable Long noteId,Authentication auth){service.delete(uuid,noteId,auth);}
}

@Service
class NoteService {
    private final OrderRepository orders;private final OrderNoteRepository notes;private final AuditService audit;
    NoteService(OrderRepository orders,OrderNoteRepository notes,AuditService audit){this.orders=orders;this.notes=notes;this.audit=audit;}
    private Order order(UUID uuid){return orders.findByPublicId(uuid).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Заказ не найден"));}
    private OrderNote note(Long id,Integer orderId){
        OrderNote n=notes.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Заметка не найдена"));
        if(!n.getOrderId().equals(orderId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Заметка не найдена");
        return n;
    }
    private Integer userId(Authentication auth){return Math.toIntExact(((Number) ((Jwt) auth.getPrincipal()).getClaim("uid")).longValue());}
    private void authorize(OrderNote n,Authentication auth){
        boolean admin=auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_ADMIN"));
        if(!admin && !java.util.Objects.equals(n.getAuthorUserId(),userId(auth))) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Изменять заметку может автор или администратор");
    }
    @Transactional(readOnly=true) public List<OrderNoteController.NoteView> list(UUID uuid){return notes.findByOrderIdOrderByPinnedDescCreatedAtDesc(order(uuid).getId()).stream().map(OrderNoteController.NoteView::from).toList();}
    @Transactional public OrderNoteController.NoteView add(UUID uuid,OrderNoteController.NoteRequest req,Authentication auth){
        Order o=order(uuid);OrderNote n=notes.save(new OrderNote(o.getId(),userId(auth),auth.getName(),req.body(),req.pinned()));
        audit.log("NOTE_CREATE","ORDER",uuid,"Создана заметка");return OrderNoteController.NoteView.from(n);
    }
    @Transactional public OrderNoteController.NoteView update(UUID uuid,Long id,OrderNoteController.NoteRequest req,Authentication auth){
        Order o=order(uuid);OrderNote n=note(id,o.getId());authorize(n,auth);n.update(req.body(),req.pinned());
        audit.log("NOTE_UPDATE","ORDER",uuid,"Изменена заметка #"+id);return OrderNoteController.NoteView.from(n);
    }
    @Transactional public void delete(UUID uuid,Long id,Authentication auth){
        Order o=order(uuid);OrderNote n=note(id,o.getId());authorize(n,auth);notes.delete(n);
        audit.log("NOTE_DELETE","ORDER",uuid,"Удалена заметка #"+id);
    }
}
