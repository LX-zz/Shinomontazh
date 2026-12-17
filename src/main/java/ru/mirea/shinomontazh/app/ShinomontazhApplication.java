package ru.mirea.shinomontazh.app;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import ru.mirea.shinomontazh.service.UserSession;

import java.io.IOException;
import java.net.URL;

public class ShinomontazhApplication extends Application {

        private static Stage primaryStage;

        @Override
        public void start(Stage stage) throws Exception {

                primaryStage = stage;

                primaryStage.setOnCloseRequest(event -> {
                        UserSession.logout();
                });

                showLoginWindow();
        }

        public static void showLoginWindow() {

                UserSession.logout();

                try {
                        Parent root = loadFXML("/fxml/login-view.fxml");

                        Scene scene = new Scene(root, 900, 700);

                        addStylesheet(scene);

                        primaryStage.setTitle(
                                        "Авторизация — Шиномонтаж");

                        primaryStage.setScene(scene);
                        primaryStage.show();

                } catch (IOException e) {
                        throw new RuntimeException(
                                        "Ошибка открытия окна авторизации", e);
                }
        }

        public static void showMainWindow() {

                // Вызывать только после успешной проверки кода.
                UserSession.login();

                try {
                        Parent root = loadFXML("/fxml/main-view.fxml");

                        Scene scene = new Scene(root, 1100, 700);

                        addStylesheet(scene);

                        primaryStage.setTitle(
                                        "Информационная система «Шиномонтаж»");

                        primaryStage.setScene(scene);
                        primaryStage.show();

                } catch (IOException e) {
                        UserSession.logout();

                        throw new RuntimeException(
                                        "Ошибка открытия главного окна", e);
                }
        }

        public static void logout() {

                UserSession.logout();

                showLoginWindow();
        }

        private static Parent loadFXML(String path)
                        throws IOException {

                URL resource = ShinomontazhApplication.class.getResource(path);

                if (resource == null) {
                        throw new IOException(
                                        "FXML-файл не найден: " + path);
                }

                FXMLLoader loader = new FXMLLoader(resource);

                return loader.load();
        }

        private static void addStylesheet(Scene scene) {

                URL css = ShinomontazhApplication.class
                                .getResource("/css/style.css");

                if (css != null) {
                        scene.getStylesheets().add(
                                        css.toExternalForm());
                }
        }

        public static void main(String[] args) {
                launch(args);
        }
}