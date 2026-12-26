package com.farmsetu.security;

import com.farmsetu.entity.enums.UserStatus;
import com.farmsetu.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * If an admin blocks a user who is currently logged in, the next API call from that user's
 * session ends the session instead of waiting for it to expire.
 */
public class BlockedUserFilter extends OncePerRequestFilter {

    private final UserRepository users;

    public BlockedUserFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails details
                && request.getRequestURI().startsWith("/api/")) {
            boolean blocked = users.findById(details.getId())
                    .map(u -> u.getStatus() == UserStatus.BLOCKED)
                    .orElse(true);
            if (blocked) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"status\":401,\"message\":\"Your account has been blocked or removed.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
