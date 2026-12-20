package com.zyntro.api.auth.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.common.api.ApiResponse;
import com.zyntro.api.observability.PrometheusScrapeAuthFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

import java.io.IOException;
import java.util.List;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectProvider<PrometheusScrapeAuthFilter> prometheusScrapeAuthFilterProvider;
    private final CorsProperties corsProperties;
    private final ObjectMapper objectMapper;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) ->
                                writeErrorResponse(res, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required."))
                        .accessDeniedHandler((req, res, accessEx) ->
                                writeErrorResponse(res, HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied."))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/homepage",
                                "/api/v1/mega-menu",
                                "/api/v1/deals/flash",
                                "/api/v1/categories/**",
                                "/api/v1/catalog/**",
                                "/api/v1/products",
                                "/api/v1/products/**",
                                "/api/v1/delivery/**",
                                "/api/v1/search",
                                "/api/v1/search/**",
                                "/api/v1/payments/installments/calculate",
                                "/api/v1/products/*/installments",
                                "/api/v1/products/*/offers"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/payments/webhooks/**"
                        ).permitAll()
                        .requestMatchers(
                                "/api/v1/cart",
                                "/api/v1/cart/items",
                                "/api/v1/cart/items/**",
                                "/api/v1/cart/coupon"
                        ).permitAll()
                        .requestMatchers(
                                "/api/v1/health",
                                "/actuator/health",
                                "/actuator/health/liveness",
                                "/actuator/health/readiness",
                                "/api/v1/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/email/verify",
                                "/api/v1/auth/email/resend",
                                "/api/v1/auth/password/forgot",
                                "/api/v1/auth/password/reset",
                                "/api/v1/auth/otp/login/send",
                                "/api/v1/auth/otp/login/verify",
                                "/api/v1/auth/oauth/providers",
                                "/api/v1/auth/oauth/exchange"
                        ).permitAll()
                        .requestMatchers("/actuator/prometheus", "/actuator/prometheus/")
                        .hasAnyRole("SUPER_ADMIN", "PROMETHEUS_SCRAPER")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        PrometheusScrapeAuthFilter scrapeFilter = prometheusScrapeAuthFilterProvider.getIfAvailable();
        if (scrapeFilter != null) {
            http.addFilterBefore(scrapeFilter, JwtAuthenticationFilter.class);
        }

        return http.build();
    }

    @Bean
    @ConditionalOnBean(PrometheusScrapeAuthFilter.class)
    public FilterRegistrationBean<PrometheusScrapeAuthFilter> prometheusScrapeAuthFilterRegistration(
            PrometheusScrapeAuthFilter filter
    ) {
        FilterRegistrationBean<PrometheusScrapeAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "X-Auth-Mode",
                "X-Requested-With",
                "Idempotency-Key",
                "X-Guest-Cart-Token",
                "X-Request-Id"
        ));
        config.setExposedHeaders(List.of("X-Guest-Cart-Token", "X-Request-Id"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private void writeErrorResponse(
            HttpServletResponse response,
            HttpStatus status,
            String errorCode,
            String message
    ) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(errorCode, message));
    }
}
