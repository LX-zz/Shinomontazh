package ru.mirea.shinomontazh.backend.auth;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;

@Service
public class AdminUserService {
    public record UserView(Integer id,String email,String displayName,String role,boolean enabled,boolean mustChangePassword){}
    public record UserPage(List<UserView> content,long totalElements,int totalPages,int number,int size){}
    public record Credentials(UserView user,String temporaryPassword){}
    private final AuthUserRepository users;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final SecureRandom random=new SecureRandom();
    public AdminUserService(AuthUserRepository users,RefreshTokenRepository tokens,PasswordEncoder encoder,AuditService audit){
        this.users=users;this.tokens=tokens;this.encoder=encoder;this.audit=audit;
    }
    @Transactional(readOnly=true) public List<UserView> list(){return users.findAll(Sort.by("id")).stream().map(this::view).toList();}
    @Transactional(readOnly=true) public UserPage page(int page,int size){
        if(page<0||size<1||size>100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Неверная пагинация");
        Page<AuthUser> p=users.findAll(PageRequest.of(page,size,Sort.by("id")));
        return new UserPage(p.getContent().stream().map(this::view).toList(),p.getTotalElements(),p.getTotalPages(),p.getNumber(),p.getSize());
    }
    @Transactional public UserView changeRole(Integer id,String role,String actor){
        AuthUser user=get(id);preventSelfChange(user,actor);
        if(!user.getRole().equals(role)){user.changeRole(role);revoke(id);audit.log("USER_ROLE","USER",null,"Изменена роль "+user.getEmail()+" -> "+role);}
        return view(user);
    }
    @Transactional public UserView changeEnabled(Integer id,boolean enabled,String actor){
        AuthUser user=get(id);preventSelfChange(user,actor);
        if(user.isEnabled()!=enabled){user.changeEnabled(enabled);revoke(id);audit.log("USER_ENABLED","USER",null,"Активность "+user.getEmail()+" -> "+enabled);}
        return view(user);
    }
    @Transactional public UserView profile(Integer id,String email,String name,String actor){
        AuthUser user=get(id);preventSelfChange(user,actor);
        String normalized=email.trim().toLowerCase(Locale.ROOT);
        if(users.existsByEmailIgnoreCase(normalized)&&!user.getEmail().equalsIgnoreCase(normalized))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Email занят");
        user.updateProfile(normalized,name==null?null:name.trim());revoke(id);
        audit.log("USER_PROFILE","USER",null,"Изменён профиль "+normalized);return view(user);
    }
    @Transactional public Credentials create(String email,String name,String role){
        String normalized=email.trim().toLowerCase(Locale.ROOT);
        if(users.existsByEmailIgnoreCase(normalized)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Email занят");
        String password=temporary();AuthUser user=new AuthUser(normalized,encoder.encode(password));
        user.updateProfile(normalized,name==null?null:name.trim());user.changeRole(role);user.temporaryPassword(encoder.encode(password));
        users.saveAndFlush(user);audit.log("USER_CREATE","USER",null,"Создан пользователь "+normalized);
        return new Credentials(view(user),password);
    }
    @Transactional public Credentials resetPassword(Integer id){
        AuthUser user=get(id);String password=temporary();user.temporaryPassword(encoder.encode(password));revoke(id);
        audit.log("USER_RESET_PASSWORD","USER",null,"Сброшен пароль "+user.getEmail());return new Credentials(view(user),password);
    }
    private String temporary(){byte[] bytes=new byte[18];random.nextBytes(bytes);return "Tmp1!"+Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);}
    private AuthUser get(Integer id){return users.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Пользователь не найден"));}
    private void preventSelfChange(AuthUser user,String actor){
        if(user.getEmail().equalsIgnoreCase(actor)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Нельзя менять собственную роль или профиль через администратора");
    }
    private void revoke(Integer id){tokens.revokeAllActiveForUser(id,OffsetDateTime.now(ZoneOffset.UTC));}
    private UserView view(AuthUser u){return new UserView(u.getId(),u.getEmail(),u.getDisplayName(),u.getRole(),u.isEnabled(),u.isMustChangePassword());}
}
