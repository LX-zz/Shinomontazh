package ru.mirea.shinomontazh.backend.auth;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

@Entity
@Table(name="app_users")
public class AuthUser {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    @Column(nullable=false,unique=true,length=255) private String email;
    @Column(name="password_hash") private String passwordHash;
    @Column(nullable=false,length=20) private String role="VIEWER";
    @Column(nullable=false) private boolean enabled=true;
    @Column(name="display_name",length=120) private String displayName;
    @Column(name="must_change_password",nullable=false) private boolean mustChangePassword=false;
    @Column(name="failed_attempts",nullable=false) private int failedAttempts=0;
    @Column(name="locked_until") private OffsetDateTime lockedUntil;
    @Column(name="created_at",nullable=false) private LocalDateTime createdAt=LocalDateTime.now();
    @Column(name="auth_version",nullable=false) private int authVersion=0;
    @Column(name="last_login_at") private LocalDateTime lastLoginAt;
    protected AuthUser(){}
    public AuthUser(String email,String hash){this.email=email;this.passwordHash=hash;}
    public Integer getId(){return id;}
    public String getEmail(){return email;}
    public String getPasswordHash(){return passwordHash;}
    public String getRole(){return role;}
    public boolean isEnabled(){return enabled;}
    public int getAuthVersion(){return authVersion;}
    public String getDisplayName(){return displayName;}
    public boolean isMustChangePassword(){return mustChangePassword;}
    public int getFailedAttempts(){return failedAttempts;}
    public OffsetDateTime getLockedUntil(){return lockedUntil;}
    public void changePasswordHash(String hash){passwordHash=hash;authVersion++;mustChangePassword=false;failedAttempts=0;lockedUntil=null;}
    public void temporaryPassword(String hash){passwordHash=hash;authVersion++;mustChangePassword=true;failedAttempts=0;lockedUntil=null;}
    public void changeRole(String newRole){role=newRole;authVersion++;}
    public void changeEnabled(boolean value){enabled=value;authVersion++;}
    public void updateProfile(String email,String displayName){this.email=email;this.displayName=displayName;authVersion++;}
    public void markLogin(){lastLoginAt=LocalDateTime.now();failedAttempts=0;lockedUntil=null;}
    public void failedLogin(){
        if(lockedUntil!=null && lockedUntil.isBefore(OffsetDateTime.now())) {failedAttempts=0;lockedUntil=null;}
        failedAttempts++;
        if(failedAttempts>=5){lockedUntil=OffsetDateTime.now().plusMinutes(15);failedAttempts=0;}
    }
    public boolean isLocked(){return lockedUntil!=null && lockedUntil.isAfter(OffsetDateTime.now());}
}
