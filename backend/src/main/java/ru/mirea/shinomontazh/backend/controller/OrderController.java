package ru.mirea.shinomontazh.backend.controller;
// прием запросов заказов от фронтенда, передача их в сервисы, получение ответа и отправка обратно на фронтенд
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.mirea.shinomontazh.backend.dto.*;
import ru.mirea.shinomontazh.backend.service.OrderService;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    public OrderController(OrderService service){this.service=service;}
    // бины сами создаются и внедряются в конструктор контроллера, что позволяет использовать их методы для обработки запросов поэтому и не пишем нью
    // бин объект которым будет управлять спринг
    // IoC дает управления созданию бинов и внедрению зависимостей в приложение, что упрощает разработку и тестирование кода
    // DI внедрение зависимостей, то есть передача необходимых объектов другим объектам

    @GetMapping public List<OrderView> all(){return service.findAll();}
    @GetMapping("/{id}") public OrderView byId(@PathVariable Integer id){return service.findById(id);}
    @GetMapping("/uuid/{uuid}") public OrderView byUuid(@PathVariable UUID uuid){return service.findByUuid(uuid);}
    @PostMapping public ResponseEntity<OrderView> create(@Valid @RequestBody CreateOrderRequest request){
        OrderView created=service.create(request);
        return ResponseEntity.created(URI.create("/api/orders/uuid/"+created.publicId())).body(created);
    }
    @PutMapping("/{id}") public OrderView update(@PathVariable Integer id,@Valid @RequestBody UpdateOrderRequest request){
        return service.update(id,request);
    }
    @DeleteMapping("/{id}") public ResponseEntity<Void> archiveLegacy(@PathVariable Integer id){
        service.delete(id);return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/uuid/{uuid}") public OrderView archive(@PathVariable UUID uuid){return service.archive(uuid);}
    @PostMapping("/uuid/{uuid}/restore") public OrderView restore(@PathVariable UUID uuid){return service.restore(uuid);}
    @DeleteMapping("/uuid/{uuid}/permanent") public ResponseEntity<Void> permanent(@PathVariable UUID uuid){
        service.permanentDelete(uuid);return ResponseEntity.noContent().build();
    }
}
