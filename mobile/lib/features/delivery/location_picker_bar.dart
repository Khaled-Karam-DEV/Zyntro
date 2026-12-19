import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';
import 'location_picker_sheet.dart';

class DeliveryBar extends StatelessWidget {
  const DeliveryBar({
    super.key,
    required this.appState,
    this.apiClient,
    this.compact = false,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;
  final bool compact;

  void _openPicker(BuildContext context) {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (_) => LocationPickerSheet(
        appState: appState,
        apiClient: apiClient,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final surface = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final textPrimary = isDark ? ZyntroColors.darkText : ZyntroColors.lightText;
    final muted = isDark ? ZyntroColors.darkMuted : ZyntroColors.lightMuted;
    final accent = isDark ? ZyntroColors.primaryDark : ZyntroColors.primary;

    return ListenableBuilder(
      listenable: appState,
      builder: (context, _) {
        final isAr = appState.isArabic;
        return Material(
          color: surface,
          borderRadius: BorderRadius.circular(ZyntroRadii.button),
          child: InkWell(
            borderRadius: BorderRadius.circular(ZyntroRadii.button),
            onTap: () => _openPicker(context),
            child: Padding(
              padding: EdgeInsetsDirectional.symmetric(
                horizontal: 12,
                vertical: compact ? 8 : 10,
              ),
              child: Row(
                children: [
                  Icon(Icons.location_on_outlined, size: 17, color: accent),
                  const SizedBox(width: 8),
                  Expanded(
                    child: RichText(
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      text: TextSpan(
                        style: TextStyle(fontSize: 12, color: muted),
                        children: [
                          TextSpan(text: isAr ? 'التوصيل إلى: ' : 'Deliver to: '),
                          TextSpan(
                            text: appState.deliveryLabel,
                            style: TextStyle(
                              fontWeight: FontWeight.w600,
                              color: textPrimary,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                  const SizedBox(width: 6),
                  Text(
                    isAr ? 'تغيير' : 'Change',
                    style: TextStyle(
                      fontSize: 11.5,
                      fontWeight: FontWeight.w600,
                      color: accent,
                    ),
                  ),
                  Icon(Icons.keyboard_arrow_down_rounded, size: 16, color: muted),
                ],
              ),
            ),
          ),
        );
      },
    );
  }
}
