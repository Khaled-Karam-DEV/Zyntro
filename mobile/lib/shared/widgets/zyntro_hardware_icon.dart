import 'package:flutter/material.dart';
import '../../data/mock_catalog.dart';
import '../../core/theme/zyntro_theme.dart';

class ZyntroHardwareIcon extends StatelessWidget {
  const ZyntroHardwareIcon({
    super.key,
    required this.kind,
    this.size = 44,
    this.accent,
  });

  final HardwareKind kind;
  final double size;
  final Color? accent;

  IconData _iconForKind() {
    switch (kind) {
      case HardwareKind.smartphone:
        return Icons.smartphone_rounded;
      case HardwareKind.laptop:
        return Icons.laptop_mac_rounded;
      case HardwareKind.tv:
        return Icons.tv_rounded;
      case HardwareKind.appliance:
        return Icons.kitchen_rounded;
      case HardwareKind.audio:
        return Icons.headphones_rounded;
      case HardwareKind.gaming:
        return Icons.sports_esports_rounded;
      case HardwareKind.smartwatch:
        return Icons.watch_rounded;
      case HardwareKind.speaker:
        return Icons.speaker_rounded;
    }
  }

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final bg = isDark ? ZyntroColors.darkRaised : ZyntroColors.lightRaised;
    final borderColor = isDark ? ZyntroColors.darkBorder : ZyntroColors.lightBorder;
    final iconColor = accent ?? (isDark ? ZyntroColors.darkText : ZyntroColors.lightText);

    return Container(
      width: size + 24,
      height: size + 24,
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(ZyntroRadii.media),
        border: Border.all(color: borderColor),
      ),
      child: Icon(
        _iconForKind(),
        size: size,
        color: iconColor,
      ),
    );
  }
}
