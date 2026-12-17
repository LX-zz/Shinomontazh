package ru.mirea.shinomontazh.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mirea.shinomontazh.backend.audit.AuditService;
import ru.mirea.shinomontazh.backend.auth.AuthDtos.*;

@Service
public class AuthService {
    private static final Duration ACCESS_TTL=Duration.ofMinutes(15);
    private static final Duration REFRESH_TTL=Duration.ofDays(7);
    private final AuthUserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final LoginAttemptService attempts;
    private final AuditService audit;
    private final SecureRandom random=new SecureRandom();
    public AuthService(AuthUserRepository users,RefreshTokenRepository refreshTokens,
                       PasswordEncoder passwordEncoder,JwtEncoder jwtEncoder,
                       LoginAttemptService attempts,AuditService audit){
        this.users=users;this.refreshTokens=refreshTokens;this.passwordEncoder=passwordEncoder;
        this.jwtEncoder=jwtEncoder;this.attempts=attempts;this.audit=audit;
    }
    @Transactional
    public TokenResponse register(RegisterRequest request){
        String email=normalize(request.email());checkPassword(request.password());
        if(users.existsByEmailIgnoreCase(email)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Пользователь уже существует");
        AuthUser user=users.saveAndFlush(new AuthUser(email,passwordEncoder.encode(request.password())));
        audit.log("REGISTER","USER",null,"Регистрация "+email);
        return issueTokens(user);
    }
    @Transactional
    public TokenResponse login(LoginRequest request){
        String email=normalize(request.email());
        AuthUser user=users.findByEmailIgnoreCase(email).orElse(null);
        if(user==null || !user.isEnabled() || user.getPasswordHash()==null || user.isLocked()){
            audit.logLogin(user==null?null:user.getId(),email,false);throw unauthorized();
        }
        if(!passwordEncoder.matches(request.password(),user.getPasswordHash())){
            attempts.failure(user.getId());audit.logLogin(user==null?null:user.getId(),email,false);throw unauthorized();
        }
        user.markLogin();
        audit.logLogin(user.getId(),email,true);
        return issueTokens(user);
    }
    @Transactional
    public TokenResponse refresh(RefreshRequest request){
        RefreshToken old=refreshTokens.findByHashForUpdate(hash(request.refreshToken())).orElseThrow(this::unauthorized);
        if(old.getRevokedAt()!=null || !old.getExpiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) throw unauthorized();
        AuthUser user=users.findById(old.getUserId()).orElseThrow(this::unauthorized);
        if(!user.isEnabled() || user.isLocked()) throw unauthorized();
        old.revoke();return issueTokens(user);
    }
    @Transactional
    public void logout(RefreshRequest request){
        refreshTokens.findByHashForUpdate(hash(request.refreshToken())).ifPresent(RefreshToken::revoke);
    }
    @Transactional
    public void changePassword(Integer userId,ChangePasswordRequest request){
        AuthUser user=users.findById(userId).orElseThrow(this::unauthorized);
        if(user.getPasswordHash()==null || !passwordEncoder.matches(request.currentPassword(),user.getPasswordHash())) throw unauthorized();
        checkPassword(request.newPassword());
        if(request.currentPassword().equals(request.newPassword())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Новый пароль должен отличаться");
        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokens.revokeAllActiveForUser(user.getId(),OffsetDateTime.now(ZoneOffset.UTC));
        audit.log("PASSWORD_CHANGED","USER",null,"Пароль изменён");
    }
    public static void checkPassword(String password){
        if(password==null || password.length()<12 || password.getBytes(StandardCharsets.UTF_8).length>72 ||
            !password.matches("(?s).*[A-Z].*") || !password.matches("(?s).*[a-z].*") ||
            !password.matches("(?s).*\\d.*") || !password.matches("(?s).*[^A-Za-z0-9].*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Пароль: 12–72 байта, заглавная и строчная буквы, цифра, спецсимвол");
    }
    private TokenResponse issueTokens(AuthUser user){
        Instant now=Instant.now();
        JwtClaimsSet claims=JwtClaimsSet.builder().issuer("shinomontazh").subject(user.getEmail())
            .issuedAt(now).expiresAt(now.plus(ACCESS_TTL)).claim("uid",user.getId())
            .claim("role",user.getRole()).claim("ver",user.getAuthVersion()).build();
        String access=jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
        byte[] bytes=new byte[32];random.nextBytes(bytes);
        String refresh=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(user.getId(),hash(refresh),OffsetDateTime.now(ZoneOffset.UTC).plus(REFRESH_TTL)));
        return new TokenResponse(access,refresh,"Bearer",ACCESS_TTL.toSeconds());
    }
    private String normalize(String email){return email.trim().toLowerCase(Locale.ROOT);}
    private String hash(String token){
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}
        catch(Exception e){throw new IllegalStateException("SHA-256",e);}
    }
    private ResponseStatusException unauthorized(){return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Неверные учётные данные или токен");}
}
