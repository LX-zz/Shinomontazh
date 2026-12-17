package ru.mirea.shinomontazh.controller;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.layout.StackPane;

import ru.mirea.shinomontazh.app.ShinomontazhApplication;
import ru.mirea.shinomontazh.service.UserSession;

import java.io.IOException;

public class MainController {

        @FXML
        private StackPane contentPane;

        @FXML
        public void initialize() {

                if (!UserSession.isAuthenticated()) {
                        return;
                }

                loadPage("/fxml/orders-view.fxml");
        }

        @FXML
        private void onOrdersClick() {

                if (!UserSession.isAuthenticated()) {
                        return;
                }

                loadPage("/fxml/orders-view.fxml");
        }

        @FXML
        private void onClientsClick() {

                if (!UserSession.isAuthenticated()) {
                        return;
                }

                loadPage("/fxml/clients-view.fxml");
        }

        @FXML
        private void onStatisticsClick() {

                if (!UserSession.isAuthenticated()) {
                        return;
                }

                loadPage("/fxml/statistics-view.fxml");
        }

        @FXML
        private void onExitButtonClick() {

                ShinomontazhApplication.logout();
        }

        private void loadPage(String fxmlPath) {

                if (!UserSession.isAuthenticated()) {
                        return;
                }

                try {
                        FXMLLoader loader = new FXMLLoader(
                                        getClass().getResource(fxmlPath));

                        Parent page = loader.load();

                        contentPane.getChildren().setAll(page);

                } catch (IOException | RuntimeException e) {

                        Alert alert = new Alert(
                                        Alert.AlertType.ERROR);

                        alert.setTitle("Ошибка");
                        alert.setHeaderText(
                                        "Не удалось открыть страницу");

                        alert.setContentText(e.getMessage());

                        alert.showAndWait();
                }
        }
}