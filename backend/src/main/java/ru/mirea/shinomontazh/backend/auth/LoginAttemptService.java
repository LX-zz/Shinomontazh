package ru.mirea.shinomontazh.backend.auth;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginAttemptService {
    private final AuthUserRepository users;
    public LoginAttemptService(AuthUserRepository users){this.users=users;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void failure(Integer id){users.findByIdForUpdate(id).ifPresent(AuthUser::failedLogin);}
}
