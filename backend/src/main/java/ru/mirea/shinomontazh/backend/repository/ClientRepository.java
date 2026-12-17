package ru.mirea.shinomontazh.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.shinomontazh.backend.domain.Client;

public interface ClientRepository extends JpaRepository<Client, Integer> {
}
