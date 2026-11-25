package ru.mirea.shinomontazh.backend.analytics;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import ru.mirea.shinomontazh.backend.domain.*;
import ru.mirea.shinomontazh.backend.dto.OrderView;
import ru.mirea.shinomontazh.backend.repository.*;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    public record Summary(long total,long active,long archived,long priority,
        BigDecimal averagePrice,BigDecimal totalRevenue,Map<String,Long> byStatus,
        Map<String,Long> byUrgency,Map<String,Long> byClient) {}
    private final OrderRepository orders;private final ClientRepository clients;
    public AnalyticsController(OrderRepository orders,ClientRepository clients){this.orders=orders;this.clients=clients;}
    @GetMapping("/summary") @Transactional(readOnly=true)
    public Summary summary(){
        List<Order> all=orders.findAll();
        List<Order> active=all.stream().filter(o->!o.isArchived()).toList();
        Map<Integer,String> names=clients.findAll().stream().collect(Collectors.toMap(Client::getId,Client::getFullName));
        BigDecimal total=active.stream().filter(o->"DONE".equals(o.getStatus())).map(Order::getPrice).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal avg=active.isEmpty()?BigDecimal.ZERO:active.stream().map(Order::getPrice).reduce(BigDecimal.ZERO,BigDecimal::add)
            .divide(BigDecimal.valueOf(active.size()),2,RoundingMode.HALF_UP);
        return new Summary(all.size(),active.size(),all.size()-active.size(),
            active.stream().filter(Order::isPriority).count(),avg,total,
            active.stream().collect(Collectors.groupingBy(Order::getStatus,TreeMap::new,Collectors.counting())),
            active.stream().collect(Collectors.groupingBy(OrderView::urgencyOf,TreeMap::new,Collectors.counting())),
            active.stream().collect(Collectors.groupingBy(o->names.getOrDefault(o.getClientId(),"Клиент #"+o.getClientId()),TreeMap::new,Collectors.counting())));
    }
}
