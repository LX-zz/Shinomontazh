package ru.mirea.shinomontazh.backend.repository;
// Работа с базой данных, репозиторий для сущности заказа
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.mirea.shinomontazh.backend.domain.Order;

public interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {
    Optional<Order> findByPublicId(UUID publicId);
    Optional<Order> findByOrderCodeIgnoreCase(String orderCode);
    boolean existsByClientId(Integer clientId);
}

// джпа предоставляет готовые методы работы с базой данных, такие как сохранение, удаление и поиск сущностей. 
// JpaSpecificationExecutor позволяет создавать сложные запросы к базе данных с использованием спецификаций.