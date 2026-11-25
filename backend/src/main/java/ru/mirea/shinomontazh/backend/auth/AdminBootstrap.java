package ru.mirea.shinomontazh.backend.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.Locale;

@Configuration
public class AdminBootstrap {
    private static final Logger log=LoggerFactory.getLogger(AdminBootstrap.class);
    @Bean
    ApplicationRunner bootstrapAdmin(AuthUserRepository users,PasswordEncoder encoder,TransactionTemplate transactions,
        @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
        @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password){
        return args->{
            if(email.isBlank() || password.isBlank()) return;
            AuthService.checkPassword(password);
            transactions.executeWithoutResult(status->{
                if(users.existsByRole("ADMIN")) return;
                String normalized=email.trim().toLowerCase(Locale.ROOT);
                if(users.existsByEmailIgnoreCase(normalized)){
                    log.warn("Bootstrap ADMIN не создан: email уже существует; назначьте роль вручную");return;
                }
                AuthUser user=new AuthUser(normalized,encoder.encode(password));
                user.changeRole("ADMIN");user.temporaryPassword(encoder.encode(password));
                users.saveAndFlush(user);
                log.info("Создан начальный ADMIN с обязательной сменой пароля");
            });
        };
    }
}
