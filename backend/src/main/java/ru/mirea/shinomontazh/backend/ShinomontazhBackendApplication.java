package ru.mirea.shinomontazh.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
// объединяет три аннотации: @Configuration, @EnableAutoConfiguration и @ComponentScan. Она указывает, что это главный класс приложения Spring Boot
public class ShinomontazhBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShinomontazhBackendApplication.class, args);
        // запускает спринг, создаёт контекст приложения, регистрирует бины и запускает веб-сервер.
    }
}
