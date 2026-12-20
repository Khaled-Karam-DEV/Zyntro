package com.zyntro.api.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PrometheusScrapeAuthFilter extends OncePerRequestFilter {

    public static final String PROMETHEUS_PATH = "/actuator/prometheus";
    public static final String ROLE_PROMETHEUS_SCRAPER = "ROLE_PROMETHEUS_SCRAPER";
    private static final String BEARER_PREFIX = "Bearer ";

    private final ObjectProvider<ObservabilityProperties> observabilityPropertiesProvider;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (matchesPrometheusPath(request)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            ObservabilityProperties props = observabilityPropertiesProvider.getIfAvailable();
            String expectedToken = props == null ? "" : props.prometheusScrapeToken();
            String providedToken = extractBearerToken(request);
            if (!expectedToken.isBlank() && providedToken != null && constantTimeEquals(expectedToken, providedToken)) {
                var authorities = List.of(new SimpleGrantedAuthority(ROLE_PROMETHEUS_SCRAPER));
                var authentication = new UsernamePasswordAuthenticationToken("prometheus-scraper", null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean matchesPrometheusPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String normalized = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length())
                : uri;
        if (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return PROMETHEUS_PATH.equals(normalized);
    }

    private String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    private boolean constantTimeEquals(String expected, String actual) {
        byte[] expectedBytes = expected.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = actual.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, actualBytes);
    }
}
