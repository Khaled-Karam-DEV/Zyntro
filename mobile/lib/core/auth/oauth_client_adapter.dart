import 'dart:convert';
import 'dart:math';
import 'package:crypto/crypto.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:sign_in_with_apple/sign_in_with_apple.dart';

class OAuthCredentialPayload {
  const OAuthCredentialPayload({
    required this.idToken,
    this.nonce,
    this.fullName,
  });

  final String idToken;
  final String? nonce;
  final String? fullName;
}

abstract class OAuthClientAdapter {
  Future<OAuthCredentialPayload?> signInWithGoogle({String? serverClientId});
  Future<OAuthCredentialPayload?> signInWithApple();
}

class DefaultOAuthClientAdapter implements OAuthClientAdapter {
  bool _googleInitialized = false;

  static String generateNonce([int byteLength = 32]) {
    final random = Random.secure();
    final bytes = List<int>.generate(byteLength, (_) => random.nextInt(256));
    return base64UrlEncode(bytes).replaceAll('=', '');
  }

  static String sha256Hex(String input) {
    final digest = sha256.convert(utf8.encode(input));
    return digest.toString();
  }

  @override
  Future<OAuthCredentialPayload?> signInWithGoogle({String? serverClientId}) async {
    final google = GoogleSignIn.instance;
    if (!_googleInitialized) {
      await google.initialize(serverClientId: serverClientId);
      _googleInitialized = true;
    }
    try {
      final account = await google.authenticate(scopeHint: const ['email', 'profile']);
      final idToken = account.authentication.idToken;
      if (idToken == null || idToken.isEmpty) {
        return null;
      }
      return OAuthCredentialPayload(
        idToken: idToken,
        fullName: account.displayName,
      );
    } on GoogleSignInException catch (ex) {
      if (ex.code == GoogleSignInExceptionCode.canceled) {
        return null;
      }
      rethrow;
    }
  }

  @override
  Future<OAuthCredentialPayload?> signInWithApple() async {
    final rawNonce = generateNonce();
    final hashedNonce = sha256Hex(rawNonce);
    try {
      final credential = await SignInWithApple.getAppleIDCredential(
        scopes: const [
          AppleIDAuthorizationScopes.email,
          AppleIDAuthorizationScopes.fullName,
        ],
        nonce: hashedNonce,
      );
      final idToken = credential.identityToken;
      if (idToken == null || idToken.isEmpty) {
        return null;
      }
      final nameParts = <String>[
        if (credential.givenName != null && credential.givenName!.trim().isNotEmpty)
          credential.givenName!.trim(),
        if (credential.familyName != null && credential.familyName!.trim().isNotEmpty)
          credential.familyName!.trim(),
      ];
      return OAuthCredentialPayload(
        idToken: idToken,
        nonce: rawNonce,
        fullName: nameParts.isEmpty ? null : nameParts.join(' '),
      );
    } on SignInWithAppleAuthorizationException catch (ex) {
      if (ex.code == AuthorizationErrorCode.canceled) {
        return null;
      }
      rethrow;
    }
  }
}
