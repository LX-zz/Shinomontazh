package ru.mirea.shinomontazh.backend.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import ru.mirea.shinomontazh.backend.domain.Client;

public final class ClientDtos {
    private ClientDtos(){}
    public record ClientRequest(
        @NotBlank @Size(max=50) String fullName,
        @NotBlank @Size(max=15) String phone,
        @Email @Size(max=50) String email) {}
    public record ClientView(Integer id,String fullName,String phone,String email,boolean active,LocalDateTime createdAt){
        public static ClientView from(Client c){return new ClientView(c.getId(),c.getFullName(),c.getPhone(),c.getEmail(),c.isActive(),c.getCreatedAt());}
    }
    public record ActiveRequest(@NotNull Boolean active) {}
}
