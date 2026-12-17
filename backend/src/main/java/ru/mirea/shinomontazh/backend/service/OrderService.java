package ru.mirea.shinomontazh.backend.service;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;
import ru.mirea.shinomontazh.backend.domain.Order;
import ru.mirea.shinomontazh.backend.dto.*;
import ru.mirea.shinomontazh.backend.repository.*;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final ClientRepository clients;
    private final AuditService audit;
    public OrderService(OrderRepository orders, ClientRepository clients, AuditService audit) {
        this.orders=orders; this.clients=clients; this.audit=audit;
    }
    @Transactional(readOnly=true)
    public List<OrderView> findAll(){
        return orders.findAll(Sort.by(Sort.Direction.DESC,"id")).stream()
            .filter(o->!o.isArchived()).map(OrderView::from).toList();
    }
    @Transactional(readOnly=true)
    public OrderView findById(Integer id){return OrderView.from(get(id));}
    @Transactional(readOnly=true)
    public OrderView findByUuid(UUID uuid){return OrderView.from(get(uuid));}
    public Order get(Integer id){return orders.findById(id).orElseThrow(()->notFound());}
    public Order get(UUID uuid){return orders.findByPublicId(uuid).orElseThrow(()->notFound());}
    private ResponseStatusException notFound(){return new ResponseStatusException(HttpStatus.NOT_FOUND,"Заказ не найден");}
    private void checkClient(Integer id){
        if(!clients.existsById(id)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Клиент не найден");
        if(!clients.findById(id).orElseThrow().isActive()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Клиент отключён");
    }
    private void checkVersion(Order o, Long version){
        if(!o.getVersion().equals(version)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Версия заказа устарела");
    }
    @Transactional @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public OrderView create(CreateOrderRequest request){
        checkClient(request.clientId());
        Order o=orders.saveAndFlush(new Order(request.carBrand(),request.carNumber(),request.serviceType(),
            request.price(),request.clientId(),Boolean.TRUE.equals(request.priority())));
        audit.log("ORDER_CREATE","ORDER",o.getPublicId(),"Создан заказ "+o.getOrderCode());
        return OrderView.from(o);
        //здесь мы берем данные из дто реквеста, проверяем клиента, создаем новый заказ и сохраняем его в базу данных, затем логируем создание заказа и возвращаем представление заказа
    }
    @Transactional @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public OrderView update(Integer id, UpdateOrderRequest request){
        Order o=get(id); checkVersion(o,request.version());
        if(o.isArchived()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Сначала восстановите заказ");
        checkClient(request.clientId());
        o.updateFields(request.carBrand(),request.carNumber(),request.serviceType(),request.status(),
            request.price(),request.clientId(),Boolean.TRUE.equals(request.priority()));
        orders.flush();
        audit.log("ORDER_UPDATE","ORDER",o.getPublicId(),"Изменён заказ "+o.getOrderCode());
        return OrderView.from(o);
    }
    @Transactional @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public void delete(Integer id){archive(get(id).getPublicId());}
    @Transactional @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public OrderView archive(UUID uuid){
        Order o=get(uuid); if(!o.isArchived()) {o.setArchived(true); orders.flush();
            audit.log("ORDER_ARCHIVE","ORDER",uuid,"Архивирован "+o.getOrderCode());}
        return OrderView.from(o);
    }
    @Transactional @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public OrderView restore(UUID uuid){
        Order o=get(uuid); if(o.isArchived()) {o.setArchived(false); orders.flush();
            audit.log("ORDER_RESTORE","ORDER",uuid,"Восстановлен "+o.getOrderCode());}
        return OrderView.from(o);
    }
    @Transactional @PreAuthorize("hasRole('ADMIN')")
    public void permanentDelete(UUID uuid){
        Order o=get(uuid); if(!o.isArchived()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Сначала архивируйте заказ");
        String code=o.getOrderCode(); orders.delete(o); orders.flush();
        audit.log("ORDER_PERMANENT_DELETE","ORDER",uuid,"Удалён "+code);
    }
}
