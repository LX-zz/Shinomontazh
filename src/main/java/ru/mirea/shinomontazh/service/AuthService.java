package ru.mirea.shinomontazh.service;

import ru.mirea.shinomontazh.exception.BusinessException;
import ru.mirea.shinomontazh.model.VerificationCode;
import ru.mirea.shinomontazh.repository.AuthRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

public class AuthService {

        // Код действует 5 минут
        private static final int CODE_LIFETIME_MINUTES = 5;

        // Максимум 5 неправильных попыток
        private static final int MAX_ATTEMPTS = 5;

        // Простая проверка формата email
        private static final Pattern EMAIL_PATTERN = Pattern.compile(
                        "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

        private final AuthRepository authRepository;
        private final EmailService emailService;
        private final SecureRandom secureRandom;

        public AuthService() {

                authRepository = new AuthRepository();

                emailService = new EmailService();

                secureRandom = new SecureRandom();
        }

        // =====================================================
        // ОТПРАВИТЬ КОД
        // =====================================================

        public void sendCode(
                        String email) throws Exception {

                email = normalizeEmail(
                                email);

                // Проверяем email
                validateEmail(
                                email);

                // Генерируем 6 цифр
                String code = generateCode();

                // В БД сохраняем не сам код,
                // а его SHA-256 хеш
                String codeHash = hashCode(
                                email,
                                code);

                // Срок действия
                LocalDateTime expiresAt = LocalDateTime
                                .now()
                                .plusMinutes(
                                                CODE_LIFETIME_MINUTES);

                // Сохраняем код в PostgreSQL
                authRepository
                                .saveVerificationCode(
                                                email,
                                                codeHash,
                                                expiresAt);

                // Отправляем настоящий код пользователю
                emailService
                                .sendVerificationCode(
                                                email,
                                                code);
        }

        // =====================================================
        // ПРОВЕРИТЬ КОД
        // =====================================================

        public boolean verifyCode(
                        String email,
                        String enteredCode) throws Exception {

                email = normalizeEmail(
                                email);

                validateEmail(
                                email);

                if (enteredCode == null
                                || enteredCode.isBlank()) {

                        throw new BusinessException(
                                        "Введите код подтверждения.");
                }

                enteredCode = enteredCode.trim();

                // Код должен состоять ровно из 6 цифр
                if (!enteredCode.matches("\\d{6}")) {

                        throw new BusinessException(
                                        "Код должен состоять из 6 цифр.");
                }

                // Получаем последний активный код из БД
                VerificationCode verificationCode = authRepository
                                .getActiveCode(
                                                email);

                if (verificationCode == null) {

                        throw new BusinessException(
                                        "Активный код не найден. Запросите новый код.");
                }

                // =================================================
                // ПРОВЕРЯЕМ СРОК ДЕЙСТВИЯ
                // =================================================

                if (LocalDateTime
                                .now()
                                .isAfter(
                                                verificationCode
                                                                .getExpiresAt())) {

                        authRepository
                                        .markCodeAsUsed(
                                                        verificationCode.getId());

                        throw new BusinessException(
                                        "Срок действия кода истёк. Запросите новый код.");
                }

                // =================================================
                // ПРОВЕРЯЕМ КОЛИЧЕСТВО ПОПЫТОК
                // =================================================

                if (verificationCode.getAttempts() >= MAX_ATTEMPTS) {

                        authRepository
                                        .markCodeAsUsed(
                                                        verificationCode.getId());

                        throw new BusinessException(
                                        "Превышено количество попыток. Запросите новый код.");
                }

                // =================================================
                // ХЕШИРУЕМ КОД, КОТОРЫЙ ВВЁЛ ПОЛЬЗОВАТЕЛЬ
                // =================================================

                String enteredCodeHash = hashCode(
                                email,
                                enteredCode);

                // =================================================
                // КОД НЕПРАВИЛЬНЫЙ
                // =================================================

                if (!enteredCodeHash.equals(
                                verificationCode.getCodeHash())) {

                        authRepository
                                        .incrementAttempts(
                                                        verificationCode.getId());

                        int remainingAttempts = MAX_ATTEMPTS
                                        - verificationCode.getAttempts()
                                        - 1;

                        if (remainingAttempts <= 0) {

                                authRepository
                                                .markCodeAsUsed(
                                                                verificationCode.getId());

                                throw new BusinessException(
                                                "Код введён неправильно слишком много раз. Запросите новый код.");
                        }

                        throw new BusinessException(
                                        "Неверный код. Осталось попыток: "
                                                        + remainingAttempts);
                }

                // =================================================
                // КОД ПРАВИЛЬНЫЙ
                // =================================================

                authRepository
                                .markCodeAsUsed(
                                                verificationCode.getId());

                // Создаём пользователя,
                // если это его первый вход.
                //
                // Если пользователь уже существует,
                // просто обновляем last_login_at.
                authRepository
                                .registerOrUpdateUser(
                                                email);

                return true;
        }

        // =====================================================
        // ГЕНЕРАЦИЯ 6-ЗНАЧНОГО КОДА
        // =====================================================

        private String generateCode() {

                int number = secureRandom.nextInt(
                                1_000_000);

                return String.format(
                                "%06d",
                                number);
        }

        // =====================================================
        // SHA-256
        // =====================================================

        private String hashCode(
                        String email,
                        String code) throws Exception {

                MessageDigest digest = MessageDigest.getInstance(
                                "SHA-256");

                String value = email
                                + ":"
                                + code;

                byte[] hash = digest.digest(
                                value.getBytes(
                                                StandardCharsets.UTF_8));

                return HexFormat
                                .of()
                                .formatHex(
                                                hash);
        }

        // =====================================================
        // ПРОВЕРКА EMAIL
        // =====================================================

        private void validateEmail(
                        String email) throws BusinessException {

                if (email == null
                                || email.isBlank()) {

                        throw new BusinessException(
                                        "Введите email.");
                }

                if (email.length() > 255) {

                        throw new BusinessException(
                                        "Email слишком длинный.");
                }

                if (!EMAIL_PATTERN
                                .matcher(email)
                                .matches()) {

                        throw new BusinessException(
                                        "Введите корректный email.");
                }
        }

        // =====================================================
        // ПРИВОДИМ EMAIL К ОДНОМУ ВИДУ
        // =====================================================

        private String normalizeEmail(
                        String email) {

                if (email == null) {
                        return "";
                }

                return email
                                .trim()
                                .toLowerCase(
                                                Locale.ROOT);
        }
}