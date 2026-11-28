package com.prf.accident_backend.config;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;
import com.prf.accident_backend.repository.UserRepository;
import com.prf.accident_backend.security.CustomUserDetailsService;
import com.prf.accident_backend.security.JwtAuthenticationFilter;
import com.prf.accident_backend.security.JwtService;

import jakarta.servlet.DispatcherType;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            CustomUserDetailsService userDetailsService)
            throws Exception {

        var jwtFilter = new JwtAuthenticationFilter(
                jwtService,
                userDetailsService
        );

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/register",
                                "/api/auth/login"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/health"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/users"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/users/**"
                        ).hasRole("ADMIN")

                        .anyRequest().authenticated()
                )

                .exceptionHandling(exception -> exception

                        .authenticationEntryPoint(
                                (request, response, e) ->
                                        response.sendError(401)
                        )

                        .accessDeniedHandler(
                                (request, response, e) ->
                                        response.sendError(403)
                        )
                )

                .addFilterBefore(
                        jwtFilter,
                        UsernamePasswordAuthenticationFilter.class
                )

                .build();
    }

    @Bean
    public CommandLineRunner createAdmin(
            UserRepository repository,
            PasswordEncoder encoder,
            @Value("${admin.email}") String email,
            @Value("${admin.password}") String password) {

        return args -> {

            if (email.isBlank() && password.isBlank()) {
                return;
            }

            if (email.isBlank()
                    || password.length() < 8
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {

                throw new IllegalArgumentException(
                        "Credenciais do administrador inválidas."
                );
            }

            String normalizedEmail =
                    email.trim().toLowerCase(Locale.ROOT);

            if (!repository.existsByEmail(normalizedEmail)) {

                User admin = new User();

                admin.setName("Administrador");
                admin.setEmail(normalizedEmail);
                admin.setPassword(encoder.encode(password));
                admin.setRole(Role.ADMIN);

                repository.save(admin);
            }
        };
    }
}