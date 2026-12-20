import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import '../../core/auth/oauth_client_adapter.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_auth_api.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../account/address_book_screen.dart';
import '../orders/orders_screen.dart';
import '../wishlist/wishlist_screen.dart';
import 'legal_info_sheet.dart';
import 'social_auth_section.dart';

class AuthScreen extends StatefulWidget {
  const AuthScreen({
    super.key,
    required this.appState,
    this.apiClient,
    this.oauthAdapter,
    this.isIosOverride,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;
  final OAuthClientAdapter? oauthAdapter;
  final bool? isIosOverride;

  @override
  State<AuthScreen> createState() => _AuthScreenState();
}

class _AuthScreenState extends State<AuthScreen> {
  late final ZyntroApiClient _api;
  late final OAuthClientAdapter _oauthAdapter;
  late final bool _ownsClient;

  OAuthProvidersModel _oauthProviders = OAuthProvidersModel.disabled;
  int _mode = 0; // 0 = Email Login, 1 = Phone OTP Login, 2 = Register
  bool _loading = false;
  bool _otpSent = false;
  bool _needsEmailVerify = false;
  String? _error;
  String? _info;

  final _nameCtrl = TextEditingController();
  final _emailCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();
  final _phoneCtrl = TextEditingController();
  final _otpCtrl = TextEditingController();

  @override
  void initState() {
    super.initState();
    _ownsClient = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _oauthAdapter = widget.oauthAdapter ?? DefaultOAuthClientAdapter();
    _loadOAuthProviders();
  }

  Future<void> _loadOAuthProviders() async {
    try {
      final providers = await _api.fetchOAuthProviders();
      if (!mounted) return;
      setState(() => _oauthProviders = providers);
    } catch (_) {
      // Keep social login hidden gracefully when offline or unavailable.
    }
  }

  Future<void> _submitSocialAuth(String provider) async {
    setState(() {
      _loading = true;
      _error = null;
      _info = null;
    });
    try {
      final OAuthCredentialPayload? cred = provider == 'APPLE'
          ? await _oauthAdapter.signInWithApple()
          : await _oauthAdapter.signInWithGoogle(
              serverClientId: _oauthProviders.googleClientId,
            );
      if (cred == null) return;
      final session = await _api.exchangeOAuthToken(
        provider: provider,
        idToken: cred.idToken,
        nonce: cred.nonce,
        fullName: cred.fullName,
      );
      if (!mounted) return;
      widget.appState.setSession(session);
      try {
        await _api.mergeGuestCart(widget.appState);
      } catch (_) {}
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _confirmAndDeleteAccount() async {
    final isAr = widget.appState.isArabic;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => Directionality(
        textDirection: isAr ? TextDirection.rtl : TextDirection.ltr,
        child: AlertDialog(
          title: Text(isAr ? 'تأكيد حذف الحساب' : 'Confirm account deletion'),
          content: Text(
            isAr
                ? 'سيتم إخفاء بياناتك الشخصية وحذف العناوين وإنهاء جميع الجلسات نهائياً مع الاحتفاظ بسجلات الفواتير المطلوبة نظامياً.'
                : 'This permanently anonymizes your profile, removes saved addresses, and revokes all active sessions while preserving required invoice history.',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(false),
              child: Text(isAr ? 'إلغاء' : 'Cancel'),
            ),
            TextButton(
              style: TextButton.styleFrom(foregroundColor: ZyntroColors.hotRed),
              onPressed: () => Navigator.of(ctx).pop(true),
              child: Text(isAr ? 'حذف نهائي' : 'Delete account'),
            ),
          ],
        ),
      ),
    );
    if (confirmed != true || !mounted) return;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      await _api.deleteMyAccount(widget.appState);
      if (!mounted) return;
      setState(() {
        _info = isAr
            ? 'تم حذف الحساب وإخفاء البيانات الشخصية.'
            : 'Account deleted and personal data anonymized.';
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  void dispose() {
    if (_ownsClient) {
      _api.close();
    }
    _nameCtrl.dispose();
    _emailCtrl.dispose();
    _passwordCtrl.dispose();
    _phoneCtrl.dispose();
    _otpCtrl.dispose();
    super.dispose();
  }

  String _friendlyError(Object ex) {
    if (ex is ApiException) return ex.message;
    return widget.appState.isArabic
        ? 'حدث خطأ ما. يرجى المحاولة مرة أخرى.'
        : 'Something went wrong. Please try again.';
  }

  Future<void> _submitEmailLogin() async {
    setState(() {
      _loading = true;
      _error = null;
      _info = null;
      _needsEmailVerify = false;
    });
    try {
      final session = await _api.loginWithEmail(_emailCtrl.text, _passwordCtrl.text);
      if (!mounted) return;
      widget.appState.setSession(session);
      try {
        await _api.mergeGuestCart(widget.appState);
      } catch (_) {}
    } on ApiException catch (ex) {
      if (!mounted) return;
      setState(() {
        _error = ex.message;
        _needsEmailVerify = ex.errorCode == 'EMAIL_NOT_VERIFIED';
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _resendEmail() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      await _api.resendVerificationEmail(_emailCtrl.text);
      if (!mounted) return;
      setState(() {
        _needsEmailVerify = false;
        _info = widget.appState.isArabic
            ? 'تم إرسال رابط التحقق. تفقد بريدك الإلكتروني.'
            : 'Verification link sent. Check your inbox.';
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _sendOtp() async {
    setState(() {
      _loading = true;
      _error = null;
      _info = null;
    });
    try {
      await _api.sendLoginOtp(_phoneCtrl.text);
      if (!mounted) return;
      setState(() {
        _otpSent = true;
        _info = widget.appState.isArabic
            ? (kDebugMode
                ? 'تم إرسال رمز مكون من 6 أرقام (راجع سجل الرسائل في الخادم).'
                : 'تم إرسال رمز تحقق مكون من 6 أرقام عبر رسالة نصية.')
            : (kDebugMode
                ? '6-digit SMS code sent (check the server SMS log).'
                : 'A 6-digit verification code has been sent via SMS.');
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _verifyOtpLogin() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final session = await _api.verifyLoginOtp(_phoneCtrl.text, _otpCtrl.text);
      if (!mounted) return;
      widget.appState.setSession(session);
      try {
        await _api.mergeGuestCart(widget.appState);
      } catch (_) {}
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _register() async {
    setState(() {
      _loading = true;
      _error = null;
      _info = null;
    });
    try {
      await _api.register(
        fullName: _nameCtrl.text,
        email: _emailCtrl.text,
        phone: _phoneCtrl.text,
        password: _passwordCtrl.text,
      );
      if (!mounted) return;
      setState(() {
        _mode = 0;
        _info = widget.appState.isArabic
            ? 'تم إنشاء الحساب. تفقد بريدك الإلكتروني لرابط التأكيد (صالح 30 دقيقة).'
            : 'Account created. Check your email for the 30-minute confirmation link.';
      });
    } catch (ex) {
      if (!mounted) return;
      setState(() => _error = _friendlyError(ex));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final session = widget.appState.session;
    final isAr = widget.appState.isArabic;
    final isDark = widget.appState.isDark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final raised = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;

    if (session != null) {
      return SafeArea(
        child: ListView(
          padding: const EdgeInsetsDirectional.all(16),
          children: [
            Container(
              padding: const EdgeInsetsDirectional.all(18),
              decoration: BoxDecoration(
                color: Theme.of(context).cardColor,
                borderRadius: BorderRadius.circular(ZyntroRadii.panel),
                border: Border.all(color: borderColor),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(session.fullName, style: const TextStyle(fontSize: 20, fontWeight: FontWeight.w600)),
                  const SizedBox(height: 4),
                  Directionality(
                    textDirection: TextDirection.ltr,
                    child: Text(session.email, style: TextStyle(fontSize: 13, color: muted)),
                  ),
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      _StatusChip(
                        label: session.emailVerified
                            ? (isAr ? 'البريد موثّق' : 'Email verified')
                            : (isAr ? 'البريد غير موثّق' : 'Email unverified'),
                        ok: session.emailVerified,
                      ),
                      _StatusChip(
                        label: session.phoneVerified
                            ? (isAr ? 'الهاتف موثّق' : 'Phone verified')
                            : (isAr ? 'الهاتف غير موثّق' : 'Phone unverified'),
                        ok: session.phoneVerified,
                      ),
                    ],
                  ),
                  const SizedBox(height: 18),
                  Material(
                    color: Colors.transparent,
                    child: Column(
                      children: [
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: const Icon(Icons.inventory_2_outlined, color: ZyntroColors.primary),
                          title: Text(isAr ? 'طلباتي' : 'My Orders'),
                          trailing: Icon(isAr ? Icons.chevron_left_rounded : Icons.chevron_right_rounded),
                          onTap: () => Navigator.of(context).push(
                            MaterialPageRoute<void>(
                              builder: (_) => OrdersScreen(
                                appState: widget.appState,
                                apiClient: widget.apiClient,
                              ),
                            ),
                          ),
                        ),
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: const Icon(Icons.favorite_border_rounded, color: ZyntroColors.primary),
                          title: Text(isAr ? 'المفضلة' : 'Wishlist'),
                          trailing: Icon(isAr ? Icons.chevron_left_rounded : Icons.chevron_right_rounded),
                          onTap: () => Navigator.of(context).push(
                            MaterialPageRoute<void>(
                              builder: (_) => WishlistScreen(
                                appState: widget.appState,
                                apiClient: widget.apiClient,
                              ),
                            ),
                          ),
                        ),
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: const Icon(Icons.location_on_outlined, color: ZyntroColors.primary),
                          title: Text(isAr ? 'العناوين المحفوظة' : 'Saved Addresses'),
                          trailing: Icon(isAr ? Icons.chevron_left_rounded : Icons.chevron_right_rounded),
                          onTap: () => Navigator.of(context).push(
                            MaterialPageRoute<void>(
                              builder: (_) => AddressBookScreen(
                                appState: widget.appState,
                                apiClient: widget.apiClient,
                              ),
                            ),
                          ),
                        ),
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: const Icon(Icons.privacy_tip_outlined, color: ZyntroColors.primary),
                          title: Text(isAr ? 'سياسة الخصوصية' : 'Privacy Policy'),
                          trailing: Icon(isAr ? Icons.chevron_left_rounded : Icons.chevron_right_rounded),
                          onTap: () => showLegalInfoSheet(
                            context,
                            type: LegalDocType.privacy,
                            isArabic: isAr,
                          ),
                        ),
                        ListTile(
                          contentPadding: EdgeInsets.zero,
                          leading: const Icon(Icons.description_outlined, color: ZyntroColors.primary),
                          title: Text(isAr ? 'شروط الاستخدام' : 'Terms of Service'),
                          trailing: Icon(isAr ? Icons.chevron_left_rounded : Icons.chevron_right_rounded),
                          onTap: () => showLegalInfoSheet(
                            context,
                            type: LegalDocType.terms,
                            isArabic: isAr,
                          ),
                        ),
                      ],
                    ),
                  ),
                  if (_error != null) ...[
                    const SizedBox(height: 8),
                    Text(_error!, style: const TextStyle(fontSize: 12, color: ZyntroColors.hotRed)),
                  ],
                  const SizedBox(height: 12),
                  SizedBox(
                    width: double.infinity,
                    child: OutlinedButton(
                      onPressed: _loading
                          ? null
                          : () async {
                              try {
                                await _api.logout(
                                  session.accessToken,
                                  refreshToken: session.refreshToken,
                                );
                              } catch (_) {}
                              if (!mounted) return;
                              widget.appState.setSession(null);
                            },
                      child: Text(isAr ? 'تسجيل الخروج' : 'Sign out'),
                    ),
                  ),
                  const SizedBox(height: 8),
                  SizedBox(
                    width: double.infinity,
                    child: TextButton.icon(
                      style: TextButton.styleFrom(foregroundColor: ZyntroColors.hotRed),
                      onPressed: _loading ? null : _confirmAndDeleteAccount,
                      icon: const Icon(Icons.delete_outline_rounded, size: 18),
                      label: Text(isAr ? 'حذف الحساب نهائياً' : 'Delete account'),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      );
    }

    return SafeArea(
      child: ListView(
        padding: const EdgeInsetsDirectional.all(16),
        children: [
          Row(
            children: [
              Container(
                width: 34,
                height: 34,
                decoration: BoxDecoration(
                  color: isDark ? ZyntroColors.darkText : ZyntroColors.lightText,
                  borderRadius: BorderRadius.circular(ZyntroRadii.button),
                ),
                child: Icon(
                  Icons.bolt_rounded,
                  color: isDark ? ZyntroColors.darkCanvas : Colors.white,
                  size: 19,
                ),
              ),
              const SizedBox(width: 10),
              Text(
                isAr ? 'تسجيل الدخول إلى Zyntro' : 'Sign in to Zyntro',
                style: const TextStyle(fontSize: 20, fontWeight: FontWeight.w600),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            isAr
                ? 'سجل الدخول بالبريد الإلكتروني أو برمز التحقق SMS'
                : 'Sign in with email or a 6-digit SMS code.',
            style: TextStyle(fontSize: 13, color: muted),
          ),
          const SizedBox(height: 16),

          Container(
            padding: const EdgeInsetsDirectional.all(16),
            decoration: BoxDecoration(
              color: Theme.of(context).cardColor,
              borderRadius: BorderRadius.circular(ZyntroRadii.panel),
              border: Border.all(color: borderColor),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                // 3-Mode Selector
                Container(
                  padding: const EdgeInsetsDirectional.all(4),
                  decoration: BoxDecoration(
                    color: raised,
                    borderRadius: BorderRadius.circular(ZyntroRadii.button),
                    border: Border.all(color: borderColor),
                  ),
                  child: Row(
                    children: [
                      _TabChip(
                        label: isAr ? 'البريد' : 'Email',
                        active: _mode == 0,
                        onTap: () => setState(() => _mode = 0),
                      ),
                      _TabChip(
                        label: isAr ? 'رمز SMS' : 'SMS OTP',
                        active: _mode == 1,
                        onTap: () => setState(() => _mode = 1),
                      ),
                      _TabChip(
                        label: isAr ? 'حساب جديد' : 'Register',
                        active: _mode == 2,
                        onTap: () => setState(() => _mode = 2),
                      ),
                    ],
                  ),
                ),

                if (_error != null) ...[
                  const SizedBox(height: 12),
                  Container(
                    padding: const EdgeInsetsDirectional.all(10),
                    decoration: BoxDecoration(
                      color: ZyntroColors.hotRed.withValues(alpha: 0.10),
                      borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      border: Border.all(color: ZyntroColors.hotRed.withValues(alpha: 0.25)),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(_error!, style: const TextStyle(fontSize: 12, color: ZyntroColors.hotRed)),
                        if (_needsEmailVerify)
                          TextButton(
                            onPressed: _loading ? null : _resendEmail,
                            child: Text(isAr ? 'إعادة إرسال رابط التحقق' : 'Resend verification email'),
                          ),
                      ],
                    ),
                  ),
                ],

                if (_info != null) ...[
                  const SizedBox(height: 12),
                  Container(
                    padding: const EdgeInsetsDirectional.all(10),
                    decoration: BoxDecoration(
                      color: raised,
                      borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      border: Border.all(color: borderColor),
                    ),
                    child: Text(_info!, style: TextStyle(fontSize: 12, color: accent)),
                  ),
                ],

                const SizedBox(height: 14),

                if (_mode == 0) ...[
                  TextField(
                    controller: _emailCtrl,
                    keyboardType: TextInputType.emailAddress,
                    textDirection: TextDirection.ltr,
                    decoration: InputDecoration(
                      labelText: isAr ? 'البريد الإلكتروني' : 'Email address',
                    ),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _passwordCtrl,
                    obscureText: true,
                    textDirection: TextDirection.ltr,
                    decoration: InputDecoration(
                      labelText: isAr ? 'كلمة المرور' : 'Password',
                    ),
                  ),
                  const SizedBox(height: 16),
                  SizedBox(
                    height: 44,
                    child: ElevatedButton(
                      onPressed: _loading ? null : _submitEmailLogin,
                      child: Text(
                        _loading
                            ? (isAr ? 'جارٍ تسجيل الدخول...' : 'Signing in...')
                            : (isAr ? 'تسجيل الدخول' : 'Sign in'),
                      ),
                    ),
                  ),
                ] else if (_mode == 1) ...[
                  Row(
                    children: [
                      Expanded(
                        child: TextField(
                          controller: _phoneCtrl,
                          keyboardType: TextInputType.phone,
                          textDirection: TextDirection.ltr,
                          decoration: InputDecoration(
                            labelText: isAr
                                ? 'رقم الموبايل (010... أو +20...)'
                                : 'Mobile number (010... or +20...)',
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      SizedBox(
                        height: 46,
                        child: OutlinedButton(
                          onPressed: _loading ? null : _sendOtp,
                          child: Text(
                            _otpSent
                                ? (isAr ? 'إعادة الإرسال' : 'Resend')
                                : (isAr ? 'إرسال' : 'Send'),
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _otpCtrl,
                    keyboardType: TextInputType.number,
                    textDirection: TextDirection.ltr,
                    maxLength: 6,
                    textAlign: TextAlign.center,
                    decoration: InputDecoration(
                      labelText: isAr ? 'رمز SMS المكون من 6 أرقام' : '6-digit SMS code',
                      counterText: '',
                    ),
                  ),
                  const SizedBox(height: 16),
                  SizedBox(
                    height: 44,
                    child: ElevatedButton(
                      onPressed: _loading ? null : _verifyOtpLogin,
                      child: Text(
                        _loading
                            ? (isAr ? 'جارٍ التحقق...' : 'Verifying...')
                            : (isAr ? 'تحقق وسجّل الدخول' : 'Verify & sign in'),
                      ),
                    ),
                  ),
                ] else ...[
                  TextField(
                    controller: _nameCtrl,
                    decoration: InputDecoration(
                      labelText: isAr ? 'الاسم الكامل' : 'Full name',
                    ),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _emailCtrl,
                    keyboardType: TextInputType.emailAddress,
                    textDirection: TextDirection.ltr,
                    decoration: InputDecoration(
                      labelText: isAr ? 'البريد الإلكتروني' : 'Email address',
                    ),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _phoneCtrl,
                    keyboardType: TextInputType.phone,
                    textDirection: TextDirection.ltr,
                    decoration: InputDecoration(
                      labelText: isAr
                          ? 'رقم الهاتف (اختياري، مثال: 0101 234 5678)'
                          : 'Phone (optional, e.g. 0101 234 5678)',
                    ),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _passwordCtrl,
                    obscureText: true,
                    textDirection: TextDirection.ltr,
                    decoration: InputDecoration(
                      labelText: isAr
                          ? 'كلمة المرور (8 أحرف على الأقل)'
                          : 'Password (8+ characters)',
                    ),
                  ),
                  const SizedBox(height: 16),
                  SizedBox(
                    height: 44,
                    child: ElevatedButton(
                      onPressed: _loading ? null : _register,
                      child: Text(
                        _loading
                            ? (isAr ? 'جارٍ الإنشاء...' : 'Creating...')
                            : (isAr ? 'إنشاء حساب' : 'Create account'),
                      ),
                    ),
                  ),
                ],
                SocialAuthSection(
                  providers: _oauthProviders,
                  isArabic: isAr,
                  isIos: widget.isIosOverride ?? (defaultTargetPlatform == TargetPlatform.iOS),
                  loading: _loading,
                  onGoogleTap: () => _submitSocialAuth('GOOGLE'),
                  onAppleTap: () => _submitSocialAuth('APPLE'),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              TextButton(
                onPressed: () => showLegalInfoSheet(
                  context,
                  type: LegalDocType.privacy,
                  isArabic: isAr,
                ),
                child: Text(
                  isAr ? 'سياسة الخصوصية' : 'Privacy Policy',
                  style: TextStyle(fontSize: 12, color: muted),
                ),
              ),
              Text('•', style: TextStyle(color: muted)),
              TextButton(
                onPressed: () => showLegalInfoSheet(
                  context,
                  type: LegalDocType.terms,
                  isArabic: isAr,
                ),
                child: Text(
                  isAr ? 'شروط الاستخدام' : 'Terms of Service',
                  style: TextStyle(fontSize: 12, color: muted),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _TabChip extends StatelessWidget {
  const _TabChip({required this.label, required this.active, required this.onTap});

  final String label;
  final bool active;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final activeText = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;

    return Expanded(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(ZyntroRadii.badge),
        child: Container(
          padding: const EdgeInsetsDirectional.symmetric(vertical: 9),
          decoration: BoxDecoration(
            color: active ? Theme.of(context).cardColor : Colors.transparent,
            borderRadius: BorderRadius.circular(ZyntroRadii.badge),
            border: active ? Border.all(color: borderColor) : null,
          ),
          alignment: Alignment.center,
          child: Text(
            label,
            style: TextStyle(
              fontSize: 12,
              fontWeight: active ? FontWeight.w600 : FontWeight.w500,
              color: active ? activeText : muted,
            ),
          ),
        ),
      ),
    );
  }
}

class _StatusChip extends StatelessWidget {
  const _StatusChip({required this.label, required this.ok});

  final String label;
  final bool ok;

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;
    final color = ok ? accent : ZyntroColors.hotRed;
    return Text(
      label,
      style: TextStyle(fontSize: 12, fontWeight: FontWeight.w500, color: color),
    );
  }
}
