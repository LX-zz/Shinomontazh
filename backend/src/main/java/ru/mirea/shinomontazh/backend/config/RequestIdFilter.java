package ru.mirea.shinomontazh.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String supplied=req.getHeader("X-Request-ID");
        String id=supplied!=null && supplied.matches("[A-Za-z0-9_-]{1,80}") ? supplied : UUID.randomUUID().toString();
        MDC.put("requestId",id);
        res.setHeader("X-Request-ID",id);
        try { chain.doFilter(req,res); } finally { MDC.remove("requestId"); }
    }
}
