import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import '../account/address_book_screen.dart';
import '../orders/orders_screen.dart';
import '../wishlist/wishlist_screen.dart';

class AuthScreen extends StatefulWidget {
  const AuthScreen({super.key, required this.appState, this.apiClient});

  final AppState appState;
  final ZyntroApiClient? apiClient;

  @override
  State<AuthScreen> createState() => _AuthScreenState();
}

class _AuthScreenState extends State<AuthScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsClient;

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
    return 'Something went wrong. Please try again.';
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
        _info = 'Verification link sent. Check your inbox.';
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
        _info = kDebugMode
            ? '6-digit SMS code sent (check the server SMS log).'
            : 'A 6-digit verification code has been sent via SMS.';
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
        _info = 'Account created. Check your email for the 30-minute confirmation link.';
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
                  Text(session.email, style: TextStyle(fontSize: 13, color: muted)),
                  const SizedBox(height: 12),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      _StatusChip(
                        label: session.emailVerified ? 'Email verified' : 'Email unverified',
                        ok: session.emailVerified,
                      ),
                      _StatusChip(
                        label: session.phoneVerified ? 'Phone verified' : 'Phone unverified',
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
                          trailing: const Icon(Icons.chevron_right_rounded),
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
                          trailing: const Icon(Icons.chevron_right_rounded),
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
                          trailing: const Icon(Icons.chevron_right_rounded),
                          onTap: () => Navigator.of(context).push(
                            MaterialPageRoute<void>(
                              builder: (_) => AddressBookScreen(
                                appState: widget.appState,
                                apiClient: widget.apiClient,
                              ),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 12),
                  SizedBox(
                    width: double.infinity,
                    child: OutlinedButton(
                      onPressed: () async {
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
                            child: const Text('Resend verification email'),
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
                      color: accent.withValues(alpha: 0.10),
                      borderRadius: BorderRadius.circular(ZyntroRadii.button),
                      border: Border.all(color: accent.withValues(alpha: 0.25)),
                    ),
                    child: Text(_info!, style: TextStyle(fontSize: 12, color: accent)),
                  ),
                ],

                const SizedBox(height: 14),

                if (_mode == 0) ...[
                  TextField(
                    controller: _emailCtrl,
                    keyboardType: TextInputType.emailAddress,
                    decoration: const InputDecoration(labelText: 'Email address'),
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _passwordCtrl,
                    obscureText: true,
                    decoration: const InputDecoration(labelText: 'Password'),
                  ),
                  const SizedBox(height: 16),
                  SizedBox(
                    height: 44,
                    child: ElevatedButton(
                      onPressed: _loading ? null : _submitEmailLogin,
                      child: Text(_loading ? 'Signing in...' : 'Sign in'),
                    ),
                  ),
                ] else if (_mode == 1) ...[
                  Row(
                    children: [
                      Expanded(
                        child: TextField(
                          controller: _phoneCtrl,
                          keyboardType: TextInputType.phone,
                          decoration: const InputDecoration(labelText: 'Mobile number (010... or +20...)'),
                        ),
                      ),
                      const SizedBox(width: 8),
                      SizedBox(
                        height: 46,
                        child: OutlinedButton(
                          onPressed: _loading ? null : _sendOtp,
                          child: Text(_otpSent ? 'Resend' : 'Send'),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  TextField(
                    controller: _otpCtrl,
                    keyboardType: TextInputType.number,
                    maxLength: 6,
                    textAlign: TextAlign.center,
                    decoration: const InputDecoration(
                      labelText: '6-digit SMS code',
                      counterText: '',
                    ),
                  ),
                  const SizedBox(height: 16),
                  SizedBox(
                    height: 44,
                    child: ElevatedButton(
                      onPressed: _loading ? null : _verifyOtpLogin,
                      child: Text(_loading ? 'Verifying...' : 'Verify & sign in'),
                    ),
                  ),
                ] else ...[
                  TextField(
                    controller: _nameCtrl,
                    decoration: const InputDecoration(labelText: 'Full name'),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _emailCtrl,
                    keyboardType: TextInputType.emailAddress,
                    decoration: const InputDecoration(labelText: 'Email address'),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _phoneCtrl,
                    keyboardType: TextInputType.phone,
                    decoration: const InputDecoration(labelText: 'Phone (optional, e.g. 0101 234 5678)'),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _passwordCtrl,
                    obscureText: true,
                    decoration: const InputDecoration(labelText: 'Password (8+ characters)'),
                  ),
                  const SizedBox(height: 16),
                  SizedBox(
                    height: 44,
                    child: ElevatedButton(
                      onPressed: _loading ? null : _register,
                      child: Text(_loading ? 'Creating...' : 'Create account'),
                    ),
                  ),
                ],
              ],
            ),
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
