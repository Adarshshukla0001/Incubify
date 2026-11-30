package com.its.backend.config;

import com.its.backend.repository.UserRepository;
import com.its.backend.security.JwtAuthFilter;
import com.its.backend.security.JwtService;
import com.its.backend.security.RestSecurityHandlers;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Security rules in two layers:
 *  1. here: which URLs are public (everything else needs a valid JWT);
 *  2. on controller methods: @PreAuthorize says WHICH ROLE may call each endpoint.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           JwtService jwtService,
                                           UserRepository userRepository,
                                           RestSecurityHandlers securityHandlers) throws Exception {
        JwtAuthFilter jwtAuthFilter = new JwtAuthFilter(jwtService, userRepository);
        http
                .csrf(AbstractHttpConfigurer::disable)           // stateless API, token in header, no cookies
                .cors(Customizer.withDefaults())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(securityHandlers)
                        .accessDeniedHandler(securityHandlers))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // register + login
                        .requestMatchers(HttpMethod.POST,
                                "/api/users/client/register", "/api/users/partner/register",
                                "/api/users/client/login", "/api/users/partner/login",
                                "/api/users/admin/login").permitAll()
                        // public browsing of approved centers and reference data
                        .requestMatchers(HttpMethod.GET, "/api/centers/approved", "/api/centers/search", "/api/centers/compare",
                                "/api/planning/estimate").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/centers/pending", "/api/centers/partner").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/centers/{id}/availability").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/planning/plan").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/centers/{id}").permitAll() // service hides non-approved centers
                        .requestMatchers(HttpMethod.GET, "/api/amenities/**", "/api/categories/**",
                                "/api/locations/**", "/api/reviews/center/**",
                                "/api/locality-intelligence/center/**").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") String allowedOrigins) {
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
