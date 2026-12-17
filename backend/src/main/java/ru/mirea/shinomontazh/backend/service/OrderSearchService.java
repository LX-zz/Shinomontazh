package ru.mirea.shinomontazh.backend.service;

import java.math.BigDecimal;
import java.util.*;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.domain.Order;
import ru.mirea.shinomontazh.backend.dto.OrderView;
import ru.mirea.shinomontazh.backend.repository.OrderRepository;

@Service
public class OrderSearchService {
    private static final Set<String> SORTS=Set.of("id","carBrand","status","price","createDate","updatedAt","orderCode");
    private static final Set<String> STATUSES=Set.of("NEW","IN_PROGRESS","DONE","CANCELLED");
    private final OrderRepository repository;
    public OrderSearchService(OrderRepository repository){this.repository=repository;}
    public record SearchParams(String query,String carBrand,Integer clientId,String status,
        Boolean priority,Boolean archived,String urgency,String tag,BigDecimal minPrice,BigDecimal maxPrice) {}
    public record OrderPage(List<OrderView> content,long totalElements,int totalPages,int number,int size,boolean first,boolean last) {}

    public Specification<Order> specification(SearchParams p){
        if(p.status()!=null && !p.status().isBlank() && !STATUSES.contains(p.status().toUpperCase(Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверный статус");
        if(p.urgency()!=null && !p.urgency().isBlank() && !Set.of("LOW","MEDIUM","HIGH").contains(p.urgency().toUpperCase(Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверный приоритет");
        if((p.minPrice()!=null && p.minPrice().signum()<0)||(p.maxPrice()!=null && p.maxPrice().signum()<0)||
            (p.minPrice()!=null && p.maxPrice()!=null && p.minPrice().compareTo(p.maxPrice())>0))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверный диапазон цен");
        return (root,q,cb)->{
            List<Predicate> list=new ArrayList<>();
            if(p.query()!=null && !p.query().isBlank()) {
                String text="%"+p.query().trim().toLowerCase(Locale.ROOT)+"%";
                list.add(cb.or(cb.like(cb.lower(root.get("carBrand")),text),
                    cb.like(cb.lower(root.get("carNumber")),text),
                    cb.like(cb.lower(root.get("orderCode")),text),
                    cb.like(cb.lower(root.get("serviceType")),text)));
            }
            if(p.carBrand()!=null && !p.carBrand().isBlank()) list.add(cb.like(cb.lower(root.get("carBrand")),"%"+p.carBrand().trim().toLowerCase(Locale.ROOT)+"%"));
            if(p.clientId()!=null) list.add(cb.equal(root.get("clientId"),p.clientId()));
            if(p.status()!=null && !p.status().isBlank()) list.add(cb.equal(root.get("status"),p.status().toUpperCase(Locale.ROOT)));
            if(p.priority()!=null) list.add(cb.equal(root.get("priority"),p.priority()));
            if(p.archived()!=null) list.add(cb.equal(root.get("archived"),p.archived()));
            if(p.minPrice()!=null) list.add(cb.greaterThanOrEqualTo(root.get("price"),p.minPrice()));
            if(p.maxPrice()!=null) list.add(cb.lessThanOrEqualTo(root.get("price"),p.maxPrice()));
            if(p.tag()!=null && !p.tag().isBlank()) {
                list.add(cb.isMember(p.tag().trim().toLowerCase(Locale.ROOT),root.get("tags")));
            }
            if(p.urgency()!=null && !p.urgency().isBlank()) {
                Predicate high=cb.and(cb.isTrue(root.get("priority")),root.get("status").in("NEW","IN_PROGRESS"));
                Predicate medium=cb.or(cb.equal(root.get("status"),"IN_PROGRESS"),cb.isTrue(root.get("priority")));
                switch(p.urgency().toUpperCase(Locale.ROOT)) {
                    case "HIGH" -> list.add(high);
                    case "MEDIUM" -> list.add(cb.and(cb.not(high),medium));
                    case "LOW" -> list.add(cb.not(medium));
                }
            }
            return cb.and(list.toArray(new Predicate[0]));
        };
    }
    @Transactional(readOnly=true)
    public OrderPage search(SearchParams params,int page,int size,String sortBy,String direction){
        if(page<0 || size<1 || size>100 || !SORTS.contains(sortBy) ||
            !("asc".equalsIgnoreCase(direction)||"desc".equalsIgnoreCase(direction)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверная пагинация или сортировка");
        Page<Order> found=repository.findAll(specification(params),PageRequest.of(page,size,Sort.by(Sort.Direction.fromString(direction),sortBy)));
        return new OrderPage(found.getContent().stream().map(OrderView::from).toList(),found.getTotalElements(),
            found.getTotalPages(),found.getNumber(),found.getSize(),found.isFirst(),found.isLast());
    }
    @Transactional(readOnly=true)
    public List<Order> exportRows(SearchParams params){
        List<Order> rows=repository.findAll(specification(params),Sort.by(Sort.Direction.DESC,"createDate"));
        rows.forEach(o->o.getTags().size());
        return rows;
    }
}
