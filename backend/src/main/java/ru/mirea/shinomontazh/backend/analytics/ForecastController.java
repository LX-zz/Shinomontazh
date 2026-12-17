package ru.mirea.shinomontazh.backend.analytics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/analytics")
public class ForecastController {

    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final String forecastUrl;

    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    public ForecastController(
        JdbcTemplate db,
        ObjectMapper mapper,
        @Value("${FORECAST_URL:http://forecast:8000}")
        String forecastUrl
    ) {
        this.db = db;
        this.mapper = mapper;
        this.forecastUrl = forecastUrl;
    }

    @GetMapping("/forecast")
    public ResponseEntity<JsonNode> forecast(
        @RequestParam(defaultValue = "false") boolean demo
    ) {
        try {
            String payload = demo ? "" : history();

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                    forecastUrl + (
                        demo ? "/forecast/demo" : "/forecast"
                    )
                ))

                // формирование запроса к AI-сервису , то есть смысл таков реакт - джава - пайтон - обучение и прогноз и обратно

                .timeout(Duration.ofSeconds(240))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

            HttpResponse<String> response = http.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Ошибка AI-сервиса: " + response.statusCode()
                );
            }

            return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(mapper.readTree(response.body()));

        } catch (ResponseStatusException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Прогнозирование прервано", e
            );
        } catch (Exception e) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "AI-сервис недоступен", e
            );
        }
    }

    private String history() {
        return db.queryForObject("""
            WITH bounds AS (
                SELECT CASE
                    WHEN MIN(create_date::date) IS NULL
                    THEN NULL
                    ELSE GREATEST(
                        MIN(create_date::date),
                        CURRENT_DATE - 730
                    )
                END AS first_day
                FROM public.orders
                WHERE create_date < CURRENT_DATE
                  AND status <> 'CANCELLED'
            ),
            calendar AS (
                SELECT generate_series(
                    first_day,
                    CURRENT_DATE - 1,
                    interval '1 day'
                )::date AS day
                FROM bounds
            ),
            daily AS (
                SELECT
                    c.day,
                    COUNT(o.id) AS orders,
                    COALESCE(SUM(o.price), 0) AS revenue
                FROM calendar c
                LEFT JOIN public.orders o
                    ON o.create_date::date = c.day
                    AND o.status <> 'CANCELLED'
                GROUP BY c.day
            )
            SELECT json_build_object(
                'days',
                COALESCE(
                    json_agg(
                        json_build_object(
                            'day', day,
                            'orders', orders,
                            'revenue', revenue
                        ) ORDER BY day
                    ),
                    '[]'::json
                )
            )::text
            FROM daily
            """, String.class);
    }
}
