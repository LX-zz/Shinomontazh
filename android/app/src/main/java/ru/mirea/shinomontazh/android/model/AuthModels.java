package ru.mirea.shinomontazh.android.model;

public final class AuthModels {

    public static class LoginRequest {
        public final String email;
        public final String password;

        public LoginRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static class RefreshRequest {
        public final String refreshToken;

        public RefreshRequest(String refreshToken) {
            this.refreshToken = refreshToken;
        }
    }

    public static class ChangePasswordRequest {
        public final String currentPassword;
        public final String newPassword;

        public ChangePasswordRequest(String currentPassword, String newPassword) {
            this.currentPassword = currentPassword;
            this.newPassword = newPassword;
        }
    }

    public static class TokenResponse {
        public String accessToken;
        public String refreshToken;
        public String tokenType;
        public long expiresIn;
    }

    public static class UserView {
        public int id;
        public String email;
        public String displayName;
        public String role;
        public boolean enabled;
        public boolean mustChangePassword;
    }
}
