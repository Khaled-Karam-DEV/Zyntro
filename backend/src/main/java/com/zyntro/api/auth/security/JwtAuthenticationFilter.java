package com.zyntro.api.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.auth.controller.AuthCookieHelper;
import com.zyntro.api.common.api.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String ACCESS_COOKIE_NAME = "zyntro_access_token";
    public static final String CSRF_HEADER_NAME = "X-Requested-With";
    public static final String CSRF_HEADER_VALUE = "XMLHttpRequest";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final Set<String> MUTATING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        ExtractedToken extracted = extractToken(request);

        if (extracted != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            if (extracted.fromCookie()
                    && MUTATING_METHODS.contains(request.getMethod())
                    && !CSRF_HEADER_VALUE.equalsIgnoreCase(request.getHeader(CSRF_HEADER_NAME))) {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                response.setCharacterEncoding("UTF-8");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(
                        response.getWriter(),
                        ApiResponse.error("CSRF_REQUIRED", "Missing required CSRF header for cookie authentication.")
                );
                return;
            }

            try {
                ZyntroPrincipal principal = jwtService.parseAccessToken(extracted.token());
                if (!tokenBlacklistService.isBlacklisted(principal.jti())
                        && !tokenBlacklistService.isRevokedForUser(principal.userId(), principal.issuedAt())) {
                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name()));
                    var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    MDC.put("userId", principal.userId().toString());
                    MDC.put("role", principal.role().name());
                }
            } catch (RuntimeException ex) {
                SecurityContextHolder.clearContext();
            }
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("userId");
            MDC.remove("role");
        }
    }

    private ExtractedToken extractToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                return new ExtractedToken(token, false);
            }
        }

        String cookieToken = AuthCookieHelper.findCookieValue(request, ACCESS_COOKIE_NAME);
        return cookieToken != null ? new ExtractedToken(cookieToken, true) : null;
    }

    private record ExtractedToken(String token, boolean fromCookie) {
    }
}
