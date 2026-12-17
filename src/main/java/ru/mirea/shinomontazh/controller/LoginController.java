package ru.mirea.shinomontazh.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import ru.mirea.shinomontazh.app.ShinomontazhApplication;
import ru.mirea.shinomontazh.service.AuthService;
import ru.mirea.shinomontazh.service.UserSession;

public class LoginController {

        @FXML
        private TextField emailField;

        @FXML
        private TextField codeField;

        @FXML
        private Button sendCodeButton;

        @FXML
        private Button loginButton;

        @FXML
        private Label statusLabel;

        private final AuthService authService = new AuthService();

        @FXML
        public void initialize() {

                codeField.setDisable(true);
                loginButton.setDisable(true);

                codeField.textProperty().addListener(
                                (observable, oldValue, newValue) -> {

                                        String filtered = newValue.replaceAll("\\D", "");

                                        if (filtered.length() > 6) {
                                                filtered = filtered.substring(0, 6);
                                        }

                                        if (!filtered.equals(newValue)) {
                                                codeField.setText(filtered);
                                        }
                                });
        }

        @FXML
        private void onSendCodeButtonClick() {

                String email = emailField.getText().trim();

                if (email.isBlank()) {
                        showError("Введите email.");
                        emailField.requestFocus();
                        return;
                }

                try {
                        sendCodeButton.setDisable(true);

                        statusLabel.setText("Отправляем код...");

                        authService.sendCode(email);

                        codeField.setDisable(false);
                        loginButton.setDisable(false);

                        statusLabel.setText("Код отправлен на " + email);

                        codeField.clear();
                        codeField.requestFocus();

                } catch (Exception e) {

                        statusLabel.setText("");
                        showError(e.getMessage());

                } finally {

                        sendCodeButton.setDisable(false);
                }
        }

        @FXML
        private void onLoginButtonClick() {

                String email = emailField.getText().trim();
                String code = codeField.getText().trim();

                if (email.isBlank()) {
                        showError("Введите email.");
                        emailField.requestFocus();
                        return;
                }

                if (code.length() != 6) {
                        showError("Введите шестизначный код подтверждения.");
                        codeField.requestFocus();
                        return;
                }

                try {

                        boolean success = authService.verifyCode(email, code);

                        if (success) {

                                UserSession.login();

                                statusLabel.setText("Авторизация успешна.");

                                ShinomontazhApplication.showMainWindow();
                        }

                } catch (Exception e) {

                        UserSession.logout();

                        showError(e.getMessage());

                        codeField.requestFocus();
                }
        }

        @FXML
        private void onResendCodeButtonClick() {
                onSendCodeButtonClick();
        }

        private void showError(String message) {

                Alert alert = new Alert(Alert.AlertType.ERROR);

                alert.setTitle("Ошибка");
                alert.setHeaderText("Ошибка авторизации");
                alert.setContentText(message);

                alert.showAndWait();
        }
}