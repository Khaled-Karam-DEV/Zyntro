package com.zyntro.api.auth;

import com.zyntro.api.auth.config.OAuthProperties;
import com.zyntro.api.auth.domain.OAuthProvider;
import com.zyntro.api.auth.security.JwksOAuthIdTokenVerifier;
import com.zyntro.api.auth.security.VerifiedOAuthClaims;
import com.zyntro.api.common.exception.AppException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwksOAuthIdTokenVerifierTest {

    private static KeyPair rsaKeyPair;
    private static KeyPair wrongRsaKeyPair;
    private static String jwksJson;

    @BeforeAll
    static void initKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        rsaKeyPair = generator.generateKeyPair();
        wrongRsaKeyPair = generator.generateKeyPair();

        RSAPublicKey pub = (RSAPublicKey) rsaKeyPair.getPublic();
        String n = Base64.getUrlEncoder().withoutPadding().encodeToString(unsignedBytes(pub.getModulus().toByteArray()));
        String e = Base64.getUrlEncoder().withoutPadding().encodeToString(unsignedBytes(pub.getPublicExponent().toByteArray()));
        jwksJson = """
                {"keys":[{"kty":"RSA","use":"sig","alg":"RS256","kid":"test-kid-1","n":"%s","e":"%s"}]}
                """.formatted(n, e);
    }

    private static byte[] unsignedBytes(byte[] raw) {
        if (raw.length > 1 && raw[0] == 0) {
            byte[] stripped = new byte[raw.length - 1];
            System.arraycopy(raw, 1, stripped, 0, stripped.length);
            return stripped;
        }
        return raw;
    }

    private JwksOAuthIdTokenVerifier verifier(OAuthProperties props) {
        return new JwksOAuthIdTokenVerifier(props, uri -> jwksJson);
    }

    private OAuthProperties configuredProps() {
        return new OAuthProperties(
                new OAuthProperties.ProviderConfig(true, List.of("google-client-id.apps.googleusercontent.com"), "https://example.test/google/jwks"),
                new OAuthProperties.ProviderConfig(true, List.of("com.zyntro.app"), "https://example.test/apple/jwks"),
                3600
        );
    }

    @Test
    void verifyGoogleTokenSuccess() {
        String token = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://accounts.google.com")
                .subject("google-sub-123")
                .audience().add("google-client-id.apps.googleusercontent.com").and()
                .claim("email", "buyer@example.com")
                .claim("email_verified", true)
                .claim("name", "Tariq Hassan")
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(rsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();

        VerifiedOAuthClaims claims = verifier(configuredProps()).verify(OAuthProvider.GOOGLE, token, null);

        assertThat(claims.provider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(claims.subject()).isEqualTo("google-sub-123");
        assertThat(claims.email()).isEqualTo("buyer@example.com");
        assertThat(claims.emailVerified()).isTrue();
        assertThat(claims.fullName()).isEqualTo("Tariq Hassan");
    }

    @Test
    void verifyAppleTokenWithSha256NonceSuccess() throws Exception {
        String rawNonce = "secure-random-nonce-xyz";
        String hashedNonce = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(rawNonce.getBytes(StandardCharsets.UTF_8))
        );

        String token = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://appleid.apple.com")
                .subject("apple-sub-456")
                .audience().add("com.zyntro.app").and()
                .claim("email", "apple@privaterelay.appleid.com")
                .claim("email_verified", "true")
                .claim("nonce", hashedNonce)
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(rsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();

        VerifiedOAuthClaims claims = verifier(configuredProps()).verify(OAuthProvider.APPLE, token, rawNonce);

        assertThat(claims.provider()).isEqualTo(OAuthProvider.APPLE);
        assertThat(claims.subject()).isEqualTo("apple-sub-456");
        assertThat(claims.emailVerified()).isTrue();
    }

    @Test
    void rejectsWrongSignatureWrongIssuerWrongAudienceExpiredBadNonceAndAlgConfusion() {
        JwksOAuthIdTokenVerifier v = verifier(configuredProps());

        String badSig = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://accounts.google.com")
                .subject("sub")
                .audience().add("google-client-id.apps.googleusercontent.com").and()
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(wrongRsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        assertInvalidToken(() -> v.verify(OAuthProvider.GOOGLE, badSig, null));

        String wrongIssuer = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://evil.example.com")
                .subject("sub")
                .audience().add("google-client-id.apps.googleusercontent.com").and()
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(rsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        assertInvalidToken(() -> v.verify(OAuthProvider.GOOGLE, wrongIssuer, null));

        String wrongAud = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://accounts.google.com")
                .subject("sub")
                .audience().add("other-client-id").and()
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(rsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        assertInvalidToken(() -> v.verify(OAuthProvider.GOOGLE, wrongAud, null));

        String expired = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://accounts.google.com")
                .subject("sub")
                .audience().add("google-client-id.apps.googleusercontent.com").and()
                .expiration(Date.from(Instant.now().minusSeconds(600)))
                .signWith(rsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        assertInvalidToken(() -> v.verify(OAuthProvider.GOOGLE, expired, null));

        String badNonce = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://appleid.apple.com")
                .subject("sub")
                .audience().add("com.zyntro.app").and()
                .claim("nonce", "expected-nonce-hash")
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(rsaKeyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        assertInvalidToken(() -> v.verify(OAuthProvider.APPLE, badNonce, "wrong-nonce"));

        String hs256 = Jwts.builder()
                .header().keyId("test-kid-1").and()
                .issuer("https://accounts.google.com")
                .subject("sub")
                .audience().add("google-client-id.apps.googleusercontent.com").and()
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(Keys.hmacShaKeyFor("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
        assertInvalidToken(() -> v.verify(OAuthProvider.GOOGLE, hs256, null));
    }

    @Test
    void disabledProviderThrowsServiceUnavailable() {
        OAuthProperties disabled = new OAuthProperties(
                new OAuthProperties.ProviderConfig(false, List.of(), null),
                new OAuthProperties.ProviderConfig(false, List.of(), null),
                3600
        );
        assertThatThrownBy(() -> verifier(disabled).verify(OAuthProvider.GOOGLE, "tok", null))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("OAUTH_PROVIDER_DISABLED");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                });
    }

    private static void assertInvalidToken(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getErrorCode()).isEqualTo("OAUTH_TOKEN_INVALID");
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                });
    }
}
