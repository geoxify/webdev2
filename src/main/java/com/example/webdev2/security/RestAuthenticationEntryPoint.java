package com.example.webdev2.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Returns a structured {@code 401 Unauthorized} JSON {@code ErrorResponse} payload for
 * unauthenticated requests instead of redirecting API clients to an HTML login page.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        writeJsonError(
                response,
                HttpStatus.UNAUTHORIZED.value(),
                "Authentication required. Please sign in to continue."
        );
    }

    static void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String json = "{"
                + "\"status\":" + status + ","
                + "\"message\":\"" + escapeJson(message) + "\","
                + "\"timestamp\":\"" + Instant.now().toString() + "\","
                + "\"errors\":null"
                + "}";
        response.getWriter().write(json);
    }

    private static String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }
}
