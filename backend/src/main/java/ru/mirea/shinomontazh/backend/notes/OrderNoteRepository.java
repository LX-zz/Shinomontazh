package ru.mirea.shinomontazh.backend.notes;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface OrderNoteRepository extends JpaRepository<OrderNote,Long> {
    List<OrderNote> findByOrderIdOrderByPinnedDescCreatedAtDesc(Integer orderId);
}
