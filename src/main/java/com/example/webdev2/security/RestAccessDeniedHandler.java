package com.example.webdev2.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Returns a structured {@code 403 Forbidden} JSON error payload for insufficient role,
 * ownership denial, or invalid/missing CSRF tokens.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        String message;
        if (accessDeniedException instanceof CsrfException) {
            message = "Invalid or missing CSRF token. Refresh your session security token and retry.";
        } else {
            message = "Access denied: your account does not have permission for this resource or action.";
        }
        RestAuthenticationEntryPoint.writeJsonError(response, HttpStatus.FORBIDDEN.value(), message);
    }
}
