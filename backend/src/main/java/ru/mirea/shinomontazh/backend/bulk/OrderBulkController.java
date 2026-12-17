package ru.mirea.shinomontazh.backend.bulk;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;
import ru.mirea.shinomontazh.backend.domain.Order;
import ru.mirea.shinomontazh.backend.repository.OrderRepository;

@RestController
@RequestMapping("/api/orders/bulk")
@PreAuthorize("hasAnyRole('USER','ADMIN')")
public class OrderBulkController {
    public record BulkRequest(
        @NotEmpty @Size(max=100) List<@NotNull UUID> ids,
        @NotBlank @Pattern(regexp="ARCHIVE|RESTORE|SET_STATUS|ADD_TAG|REMOVE_TAG") String action,
        String status, String tag) {}
    public record BulkResult(int successful, int failed, List<UUID> succeeded, Map<UUID,String> errors) {}
    private final BulkService service;
    public OrderBulkController(BulkService service){this.service=service;}
    @PostMapping public BulkResult execute(@Valid @RequestBody BulkRequest request){return service.execute(request);}
}

@Service
class BulkService {
    private final BulkWorker worker;
    BulkService(BulkWorker worker){this.worker=worker;}
    public OrderBulkController.BulkResult execute(OrderBulkController.BulkRequest request){
        List<UUID> ok=new ArrayList<>();Map<UUID,String> errors=new LinkedHashMap<>();
        for(UUID uuid:new LinkedHashSet<>(request.ids())){
            try {worker.apply(uuid,request.action(),request.status(),request.tag());ok.add(uuid);}
            catch(Exception ex){
                String message=ex instanceof ResponseStatusException e ? e.getReason() : "Не удалось изменить заказ";
                errors.put(uuid,message);
            }
        }
        return new OrderBulkController.BulkResult(ok.size(),errors.size(),ok,errors);
    }
}

@Service
class BulkWorker {
    private final OrderRepository orders;private final AuditService audit;
    BulkWorker(OrderRepository orders,AuditService audit){this.orders=orders;this.audit=audit;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void apply(UUID uuid,String action,String status,String tag){
        Order o=orders.findByPublicId(uuid).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Заказ не найден"));
        switch(action){
            case "ARCHIVE" -> o.setArchived(true);
            case "RESTORE" -> o.setArchived(false);
            case "SET_STATUS" -> {
                if(status==null || !status.matches("NEW|IN_PROGRESS|DONE|CANCELLED"))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверный статус");
                if(o.isArchived()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Заказ в архиве");
                o.setStatus(status);
            }
            case "ADD_TAG", "REMOVE_TAG" -> {
                if(tag==null || !tag.trim().matches("[\\p{L}\\p{N}_ -]{1,40}"))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Недопустимый тег");
                String normalized=tag.trim().toLowerCase(Locale.ROOT);
                if(action.equals("ADD_TAG")) o.addTag(normalized); else o.removeTag(normalized);
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверное действие");
        }
        orders.flush();
        audit.log("ORDER_BULK_"+action,"ORDER",uuid,"Массовая операция "+action);
    }
}
