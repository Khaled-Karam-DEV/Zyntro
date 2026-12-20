package com.zyntro.api.auth.security;

import com.zyntro.api.auth.domain.OAuthProvider;

public interface OAuthIdTokenVerifier {

    VerifiedOAuthClaims verify(OAuthProvider provider, String idToken, String rawNonce);
}
