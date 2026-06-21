package com.comsigan.timetable.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import java.util.Objects;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/assets/**", "/favicon.svg", "/icons.svg", "/index.html").permitAll()
                        .requestMatchers("/api/v1/auth/csrf").permitAll()
                        .requestMatchers("/api/v1/auth/admin").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/timetables/*/view").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/timetables/*/teacher-view").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/timetables/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/timetables/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/timetables/**", "/api/v1/timetables/changes/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    UserDetailsService userDetailsService(
            @Value("${ourtimetable.admin.username:}") String username,
            @Value("${ourtimetable.admin.password:}") String password,
            PasswordEncoder passwordEncoder) {
        if (username.isBlank() || password.isBlank() || Objects.equals(password, "admin1234")) {
            throw new IllegalStateException("Set OURTIMETABLE_ADMIN_USERNAME and a non-default OURTIMETABLE_ADMIN_PASSWORD before starting OurTimetable.");
        }

        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(passwordEncoder.encode(password))
                .roles("ADMIN")
                .build());
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
