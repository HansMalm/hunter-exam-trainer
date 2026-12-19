package com.hunterexam.backend.security;

import com.hunterexam.backend.exception.AccountDeletedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;

/**
 * Returns JSON in the same shape as {@code GlobalExceptionHandler} when the
 * filter chain rejects a token because the user was deleted.
 * <p>
 * Registered as a bean from {@code SecurityConfig} (not a {@code @Component}),
 * so {@code @WebMvcTest} slices that include {@code SecurityConfig} still get
 * it without having to list every security bean.
 */
public class ApiErrorAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException)
        throws IOException {

        Throwable cause = authException.getCause();

        if (cause instanceof AccountDeletedException deleted) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            JSON.writeValue(response.getWriter(),
                Map.of("code", AccountDeletedException.CODE, "message", deleted.getMessage()));
            return;
        }

        // Default behavior for every other case: standard 401 with
        // WWW-Authenticate: Bearer.
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader("WWW-Authenticate", "Bearer error=\"invalid_token\"");
    }
}
