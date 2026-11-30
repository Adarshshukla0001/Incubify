package com.its.backend.security;

import com.its.backend.model.User;
import com.its.backend.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Runs once per request: reads "Authorization: Bearer <jwt>", checks it, loads the user from the database
 * (so a deactivated account or changed role takes effect immediately) and puts an AuthUser into the
 * security context. An invalid/missing token simply leaves the request anonymous; protected URLs then answer 401.
 *
 * Deliberately NOT a Spring @Component: a Filter bean is also auto-registered as a plain servlet filter,
 * which would run it outside the security chain. SecurityConfig creates it explicitly instead.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            Optional<UUID> userId = token.isEmpty() ? Optional.empty() : jwtService.parseUserId(token);
            if (userId.isPresent()) {
                Optional<User> user = userRepository.findById(userId.get());
                if (user.isPresent() && user.get().isStatus()) {
                    User u = user.get();
                    AuthUser principal = new AuthUser(u.getId(), u.getEmail(), u.getRole());
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
