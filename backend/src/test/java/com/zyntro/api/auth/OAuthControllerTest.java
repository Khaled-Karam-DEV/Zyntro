package com.zyntro.api.auth;

import com.zyntro.api.auth.config.CorsProperties;
import com.zyntro.api.auth.config.JwtProperties;
import com.zyntro.api.auth.config.SecurityConfig;
import com.zyntro.api.auth.controller.AuthCookieHelper;
import com.zyntro.api.auth.controller.OAuthController;
import com.zyntro.api.auth.domain.OAuthProvider;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.dto.AuthResponse;
import com.zyntro.api.auth.dto.OAuthExchangeRequest;
import com.zyntro.api.auth.dto.OAuthProvidersDto;
import com.zyntro.api.auth.dto.UserSummaryDto;
import com.zyntro.api.auth.security.JwtAuthenticationFilter;
import com.zyntro.api.auth.security.JwtService;
import com.zyntro.api.auth.security.TokenBlacklistService;
import com.zyntro.api.auth.service.OAuthService;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OAuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, AuthCookieHelper.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class})
@TestPropertySource(properties = {
        "zyntro.security.jwt.secret=0123456789abcdef0123456789abcdef",
        "zyntro.security.jwt.access-token-expiration-ms=900000",
        "zyntro.security.jwt.refresh-token-expiration-ms=2592000000",
        "zyntro.security.jwt.rotation-grace-window-seconds=10",
        "zyntro.security.jwt.cookie-secure=false",
        "zyntro.security.cors.allowed-origins[0]=http://localhost:3000"
})
class OAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OAuthService oAuthService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void getProvidersIsPublic() throws Exception {
        when(oAuthService.getProviders()).thenReturn(
                new OAuthProvidersDto(false, false, null, null)
        );

        mockMvc.perform(get("/api/v1/auth/oauth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.googleEnabled").value(false))
                .andExpect(jsonPath("$.data.appleEnabled").value(false));
    }

    @Test
    void exchangeWithCookieModeSetsHttpOnlyCookies() throws Exception {
        UserSummaryDto user = new UserSummaryDto(
                UUID.randomUUID(), "social@example.com", null, "Social Buyer", Role.CUSTOMER, true, false
        );
        AuthResponse auth = AuthResponse.bearer("acc-token", "ref-token", Instant.now().plusSeconds(900), user);
        when(oAuthService.exchange(any(OAuthExchangeRequest.class), anyString())).thenReturn(auth);

        mockMvc.perform(post("/api/v1/auth/oauth/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Auth-Mode", "cookie")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .content("""
                                {"provider":"GOOGLE","idToken":"sample.jwt.token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("zyntro_access_token=")))
                .andExpect(jsonPath("$.data.user.email").value("social@example.com"));
    }

    @Test
    void exchangePropagatesDisabledProvider503() throws Exception {
        when(oAuthService.exchange(any(OAuthExchangeRequest.class), anyString()))
                .thenThrow(new AppException("OAUTH_PROVIDER_DISABLED", "Disabled", HttpStatus.SERVICE_UNAVAILABLE));

        mockMvc.perform(post("/api/v1/auth/oauth/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"provider":"%s","idToken":"sample.jwt.token"}
                                """.formatted(OAuthProvider.APPLE.name())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("OAUTH_PROVIDER_DISABLED"));
    }
}
