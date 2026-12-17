package ru.mirea.shinomontazh.backend.audit;

import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final AuditRepository repository;
    public AuditService(AuditRepository repository) { this.repository = repository; }

    @Transactional(propagation = Propagation.REQUIRED)
    public void log(String action, String type, UUID id, String description) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth == null ? null : auth.getName();
        Integer userId = null;
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            Object uid = jwt.getClaim("uid");
            if (uid instanceof Number n) userId = n.intValue();
        }
        save(userId, email, action, type, id, description);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logLogin(Integer userId, String email, boolean success) {
        save(userId, email, success ? "LOGIN_SUCCESS" : "LOGIN_FAILURE", "AUTH", null,
            success ? "Успешный вход" : "Неудачная попытка входа");
    }

    private void save(Integer userId, String email, String action, String type, UUID id, String description) {
        repository.save(new AuditEvent(userId, email, action, type, id, description, MDC.get("requestId")));
    }
}
