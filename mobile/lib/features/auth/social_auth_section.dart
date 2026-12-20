import 'package:flutter/material.dart';
import '../../core/network/zyntro_auth_api.dart';
import '../../core/theme/zyntro_theme.dart';

class SocialAuthSection extends StatelessWidget {
  const SocialAuthSection({
    super.key,
    required this.providers,
    required this.isArabic,
    required this.isIos,
    required this.loading,
    required this.onGoogleTap,
    required this.onAppleTap,
  });

  final OAuthProvidersModel providers;
  final bool isArabic;
  final bool isIos;
  final bool loading;
  final VoidCallback onGoogleTap;
  final VoidCallback onAppleTap;

  @override
  Widget build(BuildContext context) {
    final showGoogle = providers.showGoogleButton(isIos: isIos);
    final showApple = providers.showAppleButton;
    if (!showGoogle && !showApple) {
      return const SizedBox.shrink();
    }

    final isDark = Theme.of(context).brightness == Brightness.dark;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: 16),
        Row(
          children: [
            Expanded(child: Divider(color: borderColor, height: 1)),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 10),
              child: Text(
                isArabic ? 'أو' : 'or',
                style: TextStyle(fontSize: 12, color: muted),
              ),
            ),
            Expanded(child: Divider(color: borderColor, height: 1)),
          ],
        ),
        const SizedBox(height: 14),
        if (showApple) ...[
          SizedBox(
            height: 44,
            child: ElevatedButton.icon(
              style: ElevatedButton.styleFrom(
                backgroundColor: isDark ? Colors.white : const Color(0xFF0A0A0A),
                foregroundColor: isDark ? const Color(0xFF0A0A0A) : Colors.white,
                elevation: 0,
              ),
              onPressed: loading ? null : onAppleTap,
              icon: const Icon(Icons.apple_rounded, size: 20),
              label: Text(isArabic ? 'المتابعة عبر Apple' : 'Continue with Apple'),
            ),
          ),
          if (showGoogle) const SizedBox(height: 10),
        ],
        if (showGoogle)
          SizedBox(
            height: 44,
            child: OutlinedButton.icon(
              style: OutlinedButton.styleFrom(
                side: BorderSide(color: borderColor),
              ),
              onPressed: loading ? null : onGoogleTap,
              icon: const Icon(Icons.g_mobiledata_rounded, size: 22),
              label: Text(isArabic ? 'المتابعة عبر Google' : 'Continue with Google'),
            ),
          ),
      ],
    );
  }
}
