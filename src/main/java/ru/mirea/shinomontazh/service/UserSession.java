package ru.mirea.shinomontazh.service;

public final class UserSession {

    private static boolean authenticated = false;

    private UserSession() {
    }

    public static void login() {
        authenticated = true;
    }

    public static void logout() {
        authenticated = false;
    }

    public static boolean isAuthenticated() {
        return authenticated;
    }
}