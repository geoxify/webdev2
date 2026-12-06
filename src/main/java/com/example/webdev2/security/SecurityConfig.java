package com.example.webdev2.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

/**
 * Spring Security 7 configuration providing server-side {@code HttpSession} authentication,
 * adaptive BCrypt password hashing, session-bound CSRF protection, JSON 401/403 error
 * handling, and role/ownership boundary enforcement.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public HttpSessionCsrfTokenRepository csrfTokenRepository() {
        HttpSessionCsrfTokenRepository repository = new HttpSessionCsrfTokenRepository();
        repository.setHeaderName("X-CSRF-TOKEN");
        return repository;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   RestAuthenticationEntryPoint authenticationEntryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler,
                                                   SecurityContextRepository securityContextRepository,
                                                   HttpSessionCsrfTokenRepository csrfTokenRepository) throws Exception {
        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
        requestHandler.setCsrfRequestAttributeName("_csrf");

        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(requestHandler)
                )
                .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
                .sessionManagement(sm -> sm
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(sf -> sf.changeSessionId())
                )
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        // Static vanilla JS portal shell (contains zero secrets or clinic PII)
                        .requestMatchers(HttpMethod.GET,
                                "/", "/index.html", "/styles.css", "/app.js", "/config.js", "/favicon.ico", "/error")
                        .permitAll()
                        // Lightweight liveness + DB probe (returns only status/database UP|DOWN)
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        // CSRF token bootstrap, login, and logout endpoints (mutations remain CSRF-protected)
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()

                        // Role-restricted API endpoints (fine-grained ownership also enforced via @PreAuthorize)
                        .requestMatchers(HttpMethod.GET, "/api/reports/**").hasAnyRole("MANAGER", "READER")
                        .requestMatchers(HttpMethod.GET, "/api/veterinarians/**").hasAnyRole("MANAGER", "READER", "OWNER")
                        .requestMatchers(HttpMethod.GET, "/api/pets/**", "/api/owners/**", "/api/appointments/**")
                        .hasAnyRole("MANAGER", "READER", "OWNER")

                        // Owner-scoped partial updates allowed for ROLE_OWNER (checked by @clinicAccessGuard) or ROLE_MANAGER
                        .requestMatchers(HttpMethod.PATCH, "/api/pets/*", "/api/owners/*").hasAnyRole("MANAGER", "OWNER")

                        // All other mutations are restricted to ROLE_MANAGER
                        .requestMatchers(HttpMethod.POST, "/api/**").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.PUT, "/api/**").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.PATCH, "/api/**").hasRole("MANAGER")
                        .requestMatchers(HttpMethod.DELETE, "/api/**").hasRole("MANAGER")

                        // Legacy Thymeleaf /tasks pages require MANAGER
                        .requestMatchers("/tasks/**").hasRole("MANAGER")
                        .anyRequest().authenticated()
                );

        return http.build();
    }
}
