package ru.mirea.shinomontazh.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import ru.mirea.shinomontazh.backend.auth.AuthService;
import ru.mirea.shinomontazh.backend.domain.Order;
import ru.mirea.shinomontazh.backend.dto.OrderView;
import ru.mirea.shinomontazh.backend.dto.CreateOrderRequest;
import ru.mirea.shinomontazh.backend.service.OrderSearchService;
import ru.mirea.shinomontazh.backend.repository.OrderRepository;
import jakarta.validation.Validation;
import static org.mockito.Mockito.mock;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestPropertySource(properties={
    "spring.datasource.url=jdbc:h2:mem:kr3test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "JWT_SECRET=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class Kr3Tests {
    @Test void contextLoads(){}
    @Test void urgencyCalculation(){
        Order o=new Order("Audi","A123AA","Шиномонтаж",BigDecimal.valueOf(1500),1,true);
        assertEquals("HIGH",OrderView.urgencyOf(o));
        o.setStatus("DONE");assertEquals("MEDIUM",OrderView.urgencyOf(o));
    }
    @Test void invalidSearchRejected(){
        OrderSearchService search = new OrderSearchService(mock(OrderRepository.class));
        OrderSearchService.SearchParams params = new OrderSearchService.SearchParams(null,null,null,null,null,false,null,null,null,null);
        assertThrows(Exception.class, () -> search.search(params,-1,10,"id","desc"));
        assertThrows(Exception.class, () -> search.search(params,0,1000,"id","desc"));
        assertThrows(Exception.class, () -> search.search(params,0,10,"invalid_column","desc"));
    }
    @Test void orderValidation(){
        var validator=Validation.buildDefaultValidatorFactory().getValidator();
        var request=new CreateOrderRequest("", "", "", BigDecimal.valueOf(-1), -1, false);
        assertTrue(validator.validate(request).size() >= 4);
    }
    @Test void passwordPolicy(){
        assertThrows(Exception.class,()->AuthService.checkPassword("123456"));
        assertDoesNotThrow(()->AuthService.checkPassword("StrongPass2026!"));
    }
}
