package ru.mirea.shinomontazh.backend.error;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrorHandler {
    private ResponseEntity<Map<String,Object>> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of(
            "timestamp", Instant.now().toString(), "status", status.value(),
            "error", status.getReasonPhrase(), "message", message,
            "requestId", String.valueOf(MDC.get("requestId"))));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String,Object>> validation(MethodArgumentNotValidException ex) {
        List<String> errors=ex.getBindingResult().getFieldErrors().stream()
            .map(e->e.getField()+": "+(e.getDefaultMessage()==null?"неверное значение":e.getDefaultMessage()))
            .limit(8).toList();
        return response(HttpStatus.BAD_REQUEST,String.join("; ",errors));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class, ConstraintViolationException.class})
    public ResponseEntity<Map<String,Object>> malformed(Exception ex) {
        return response(HttpStatus.BAD_REQUEST, "Некорректный формат или параметры запроса");
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,Object>> status(ResponseStatusException ex) {
        HttpStatus status=HttpStatus.resolve(ex.getStatusCode().value());
        return response(status==null?HttpStatus.BAD_REQUEST:status,
            ex.getReason()==null?"Ошибка запроса":ex.getReason());
    }
    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, jakarta.persistence.OptimisticLockException.class})
    public ResponseEntity<Map<String,Object>> optimistic(Exception ex) {
        return response(HttpStatus.CONFLICT,"Запись была изменена другим пользователем. Обновите страницу.");
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String,Object>> integrity(DataIntegrityViolationException ex) {
        return response(HttpStatus.CONFLICT,"Нарушено ограничение уникальности или целостности данных");
    }
}
