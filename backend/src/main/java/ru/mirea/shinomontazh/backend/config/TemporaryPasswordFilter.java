package ru.mirea.shinomontazh.backend.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mirea.shinomontazh.backend.auth.*;

public class TemporaryPasswordFilter extends OncePerRequestFilter {
    private final AuthUserRepository users;
    public TemporaryPasswordFilter(AuthUserRepository users){this.users=users;}
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
        throws ServletException,IOException {
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null && auth.getPrincipal() instanceof Jwt jwt){
            Number id=jwt.getClaim("uid");
            if(id!=null && users.findById(id.intValue()).map(AuthUser::isMustChangePassword).orElse(false)){
                String path=req.getRequestURI();
                boolean allowed=(path.equals("/api/auth/me") && req.getMethod().equals("GET")) ||
                    (path.equals("/api/auth/password") && req.getMethod().equals("PUT")) ||
                    (path.equals("/api/auth/logout") && req.getMethod().equals("POST")) ||
                    (path.equals("/api/auth/refresh") && req.getMethod().equals("POST"));
                if(!allowed){res.setStatus(403);res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"message\":\"Сначала смените временный пароль\"}");return;}
            }
        }
        chain.doFilter(req,res);
    }
}
