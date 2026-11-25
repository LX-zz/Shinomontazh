package ru.mirea.shinomontazh.backend.auth;

import jakarta.validation.constraints.*;
public final class AuthDtos {
    private AuthDtos(){}
    public record RegisterRequest(@NotBlank @Email String email,@NotBlank @Size(min=12,max=72) String password){}
    public record LoginRequest(@NotBlank String email,@NotBlank String password){}
    public record RefreshRequest(@NotBlank String refreshToken){}
    public record TokenResponse(String accessToken,String refreshToken,String tokenType,long expiresIn){}
    public record ChangePasswordRequest(@NotBlank String currentPassword,@NotBlank @Size(min=12,max=72) String newPassword){}
    public record MeResponse(Integer id,String email,String role,String displayName,boolean mustChangePassword){}
}
