package ru.mirea.shinomontazh.backend.controller;

import java.math.BigDecimal;
import org.springframework.web.bind.annotation.*;
import ru.mirea.shinomontazh.backend.service.OrderSearchService;
import ru.mirea.shinomontazh.backend.service.OrderSearchService.SearchParams;

@RestController
@RequestMapping("/api/orders/search")
public class OrderSearchController {
    private final OrderSearchService service;
    public OrderSearchController(OrderSearchService service){this.service=service;}
    @GetMapping
    public OrderSearchService.OrderPage search(
        @RequestParam(required=false) String query,
        @RequestParam(required=false) String carBrand,
        @RequestParam(required=false) Integer clientId,
        @RequestParam(required=false) String status,
        @RequestParam(required=false) Boolean priority,
        @RequestParam(required=false,defaultValue="false") Boolean archived,
        @RequestParam(required=false) String urgency,
        @RequestParam(required=false) String tag,
        @RequestParam(required=false) BigDecimal minPrice,
        @RequestParam(required=false) BigDecimal maxPrice,
        @RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="10") int size,
        @RequestParam(defaultValue="id") String sortBy,
        @RequestParam(defaultValue="desc") String direction) {
        return service.search(new SearchParams(query,carBrand,clientId,status,priority,archived,urgency,tag,minPrice,maxPrice),page,size,sortBy,direction);
    }
}
