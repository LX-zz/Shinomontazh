package ru.mirea.shinomontazh.service;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.api.services.gmail.model.Message;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

public class EmailService {

    private static final String APPLICATION_NAME =
            "Shinomontazh";

    private static final JsonFactory JSON_FACTORY =
            GsonFactory.getDefaultInstance();


    // Используем только право на отправку писем.
    private static final List<String> SCOPES =
            Collections.singletonList(
                    GmailScopes.GMAIL_SEND
            );


    private static final String CREDENTIALS_FILE_PATH =
            "/google/credentials.json";


    // Здесь Google будет хранить OAuth-токен,
    // чтобы не спрашивать разрешение при каждом запуске.
    private static final Path TOKENS_DIRECTORY_PATH =
            Path.of(
                    System.getProperty(
                            "user.home"
                    ),
                    ".shinomontazh-google-tokens"
            );


    private Gmail gmailService;


    // =====================================================
    // ОТПРАВКА КОДА
    // =====================================================

    public void sendVerificationCode(
            String recipientEmail,
            String code
    ) throws Exception {

        Gmail service =
                getGmailService();


        // Email отправителя.
        // Это НЕ пароль.
        // Аккаунт должен совпадать с тем,
        // который ты авторизуешь в браузере.
        String senderEmail =
                System.getenv(
                        "GMAIL_USERNAME"
                );


        if (senderEmail == null
                || senderEmail.isBlank()) {

            throw new IllegalStateException(
                    "Не задан GMAIL_USERNAME."
            );
        }


        // =================================================
        // ТЕМА
        // =================================================

        String subject =
                "Код подтверждения — Шиномонтаж";


        // Кодируем русскую тему в RFC 2047
        String encodedSubject =
                "=?UTF-8?B?"
                        + Base64
                        .getEncoder()
                        .encodeToString(
                                subject.getBytes(
                                        StandardCharsets.UTF_8
                                )
                        )
                        + "?=";


        // =================================================
        // ТЕКСТ ПИСЬМА
        // =================================================

        String body = """
                Здравствуйте!

                Ваш код подтверждения для входа
                в информационную систему «Шиномонтаж»:

                %s

                Код действует 5 минут.

                Никому не сообщайте этот код.

                Если вы не пытались войти,
                просто проигнорируйте это письмо.
                """.formatted(code);


        // =================================================
        // RFC 2822 ПИСЬМО
        // =================================================

        String rawEmail =
                "From: Shinomontazh <"
                        + senderEmail
                        + ">\r\n"
                        +
                        "To: "
                        + recipientEmail
                        + "\r\n"
                        +
                        "Subject: "
                        + encodedSubject
                        + "\r\n"
                        +
                        "MIME-Version: 1.0\r\n"
                        +
                        "Content-Type: text/plain; charset=UTF-8\r\n"
                        +
                        "Content-Transfer-Encoding: 8bit\r\n"
                        +
                        "\r\n"
                        +
                        body;


        // Gmail API принимает письмо
        // в формате Base64 URL-safe.
        String encodedEmail =
                Base64
                        .getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(
                                rawEmail.getBytes(
                                        StandardCharsets.UTF_8
                                )
                        );


        Message message =
                new Message();


        message.setRaw(
                encodedEmail
        );


        // "me" означает текущий
        // OAuth-авторизованный Gmail аккаунт.
        service
                .users()
                .messages()
                .send(
                        "me",
                        message
                )
                .execute();
    }


    // =====================================================
    // СОЗДАНИЕ GMAIL SERVICE
    // =====================================================

    private Gmail getGmailService()
            throws Exception {

        if (gmailService != null) {

            return gmailService;
        }


        NetHttpTransport httpTransport =
                GoogleNetHttpTransport
                        .newTrustedTransport();


        Credential credential =
                getCredentials(
                        httpTransport
                );


        gmailService =
                new Gmail
                        .Builder(
                                httpTransport,
                                JSON_FACTORY,
                                credential
                        )
                        .setApplicationName(
                                APPLICATION_NAME
                        )
                        .build();


        return gmailService;
    }


    // =====================================================
    // GOOGLE OAUTH
    // =====================================================

    private Credential getCredentials(
            NetHttpTransport httpTransport
    ) throws Exception {

        InputStream inputStream =
                EmailService
                        .class
                        .getResourceAsStream(
                                CREDENTIALS_FILE_PATH
                        );


        if (inputStream == null) {

            throw new IllegalStateException(
                    "Не найден файл "
                            + CREDENTIALS_FILE_PATH
            );
        }


        GoogleClientSecrets clientSecrets;

        try (
                InputStreamReader reader =
                        new InputStreamReader(
                                inputStream,
                                StandardCharsets.UTF_8
                        )
        ) {

            clientSecrets =
                    GoogleClientSecrets
                            .load(
                                    JSON_FACTORY,
                                    reader
                            );
        }


        GoogleAuthorizationCodeFlow flow =
                new GoogleAuthorizationCodeFlow
                        .Builder(
                                httpTransport,
                                JSON_FACTORY,
                                clientSecrets,
                                SCOPES
                        )
                        .setDataStoreFactory(
                                new FileDataStoreFactory(
                                        TOKENS_DIRECTORY_PATH
                                                .toFile()
                                )
                        )
                        .setAccessType(
                                "offline"
                        )
                        .build();


        // После первого запуска Google
        // откроется в браузере.
        //
        // После разрешения браузер вернётся
        // на localhost:8888.
        LocalServerReceiver receiver =
                new LocalServerReceiver
                        .Builder()
                        .setPort(
                                8888
                        )
                        .build();


        return new AuthorizationCodeInstalledApp(
                flow,
                receiver
        ).authorize(
                "user"
        );
    }
}