package ru.mirea.shinomontazh.repository;

import ru.mirea.shinomontazh.model.VerificationCode;
import ru.mirea.shinomontazh.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;

public class AuthRepository {

    // =====================================================
    // СОХРАНИТЬ НОВЫЙ КОД
    // =====================================================

    public void saveVerificationCode(
            String email,
            String codeHash,
            LocalDateTime expiresAt
    ) throws Exception {

        String disableOldCodesSql = """
                UPDATE email_verification_codes
                SET used = TRUE
                WHERE LOWER(email) = LOWER(?)
                  AND used = FALSE
                """;

        String insertSql = """
                INSERT INTO email_verification_codes (
                    email,
                    code_hash,
                    expires_at,
                    attempts,
                    used
                )
                VALUES (?, ?, ?, 0, FALSE)
                """;

        try (
                Connection connection =
                        DatabaseManager.getConnection()
        ) {

            // Старые коды этого пользователя отключаем
            try (
                    PreparedStatement statement =
                            connection.prepareStatement(
                                    disableOldCodesSql
                            )
            ) {

                statement.setString(
                        1,
                        email
                );

                statement.executeUpdate();
            }


            // Записываем новый код
            try (
                    PreparedStatement statement =
                            connection.prepareStatement(
                                    insertSql
                            )
            ) {

                statement.setString(
                        1,
                        email
                );

                statement.setString(
                        2,
                        codeHash
                );

                statement.setTimestamp(
                        3,
                        Timestamp.valueOf(
                                expiresAt
                        )
                );

                statement.executeUpdate();
            }
        }
    }


    // =====================================================
    // ПОЛУЧИТЬ АКТИВНЫЙ КОД
    // =====================================================

    public VerificationCode getActiveCode(
            String email
    ) throws Exception {

        String sql = """
                SELECT
                    id,
                    email,
                    code_hash,
                    expires_at,
                    attempts
                FROM email_verification_codes
                WHERE LOWER(email) = LOWER(?)
                  AND used = FALSE
                ORDER BY id DESC
                LIMIT 1
                """;

        try (
                Connection connection =
                        DatabaseManager.getConnection();

                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setString(
                    1,
                    email
            );

            try (
                    ResultSet resultSet =
                            statement.executeQuery()
            ) {

                if (!resultSet.next()) {
                    return null;
                }

                return new VerificationCode(
                        resultSet.getInt(
                                "id"
                        ),

                        resultSet.getString(
                                "email"
                        ),

                        resultSet.getString(
                                "code_hash"
                        ),

                        resultSet
                                .getTimestamp(
                                        "expires_at"
                                )
                                .toLocalDateTime(),

                        resultSet.getInt(
                                "attempts"
                        )
                );
            }
        }
    }


    // =====================================================
    // УВЕЛИЧИТЬ КОЛИЧЕСТВО НЕВЕРНЫХ ПОПЫТОК
    // =====================================================

    public void incrementAttempts(
            int codeId
    ) throws Exception {

        String sql = """
                UPDATE email_verification_codes
                SET attempts = attempts + 1
                WHERE id = ?
                """;

        try (
                Connection connection =
                        DatabaseManager.getConnection();

                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setInt(
                    1,
                    codeId
            );

            statement.executeUpdate();
        }
    }


    // =====================================================
    // ПОМЕТИТЬ КОД ИСПОЛЬЗОВАННЫМ
    // =====================================================

    public void markCodeAsUsed(
            int codeId
    ) throws Exception {

        String sql = """
                UPDATE email_verification_codes
                SET used = TRUE
                WHERE id = ?
                """;

        try (
                Connection connection =
                        DatabaseManager.getConnection();

                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setInt(
                    1,
                    codeId
            );

            statement.executeUpdate();
        }
    }


    // =====================================================
    // СОЗДАТЬ ПОЛЬЗОВАТЕЛЯ ИЛИ ОБНОВИТЬ ВРЕМЯ ВХОДА
    // =====================================================

    public void registerOrUpdateUser(
            String email
    ) throws Exception {

        String sql = """
                INSERT INTO app_users (
                    email,
                    last_login_at
                )
                VALUES (?, NOW())

                ON CONFLICT (email)
                DO UPDATE SET
                    last_login_at = NOW()
                """;

        try (
                Connection connection =
                        DatabaseManager.getConnection();

                PreparedStatement statement =
                        connection.prepareStatement(sql)
        ) {

            statement.setString(
                    1,
                    email
            );

            statement.executeUpdate();
        }
    }
}