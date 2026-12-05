package com.takoba.api.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Fixed-window rate limit per client IP: at most {@code takoba.rate-limit.per-minute} requests
 * per minute. The window starts at the first request of that IP and ends 60 seconds later.
 * <p>
 * Runs before Spring Security so abusive traffic is rejected as early as possible.
 * {@code /actuator/health} is never limited (Takoba and Docker poll it).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = Duration.ofMinutes(1).toMillis();

    private final int limit;
    private final Cache<String, Window> windows = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMillis(WINDOW_MILLIS))
            .maximumSize(100_000)
            .build();

    public RateLimitFilter(AppProperties props) {
        this.limit = props.rateLimit().perMinute();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator/health");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Window window = windows.get(request.getRemoteAddr(), ip -> new Window(System.currentTimeMillis()));

        if (window.count.incrementAndGet() > limit) {
            long remainingMillis = window.startMillis + WINDOW_MILLIS - System.currentTimeMillis();
            long retryAfterSeconds = Math.max(1, (long) Math.ceil(remainingMillis / 1000.0));
            reject(response, retryAfterSeconds);
            return;
        }

        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(
                "{\"type\":\"about:blank\",\"title\":\"Too Many Requests\",\"status\":429,"
                        + "\"detail\":\"Rate limit exceeded: at most " + limit + " requests per minute\"}");
    }

    private static final class Window {
        private final long startMillis;
        private final AtomicInteger count = new AtomicInteger();

        private Window(long startMillis) {
            this.startMillis = startMillis;
        }
    }
}
