import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:zyntro_mobile/shared/widgets/theme_reveal_overlay.dart';

void main() {
  test('ThemeRevealClipper sucks dark layer into origin on Dark -> Light', () {
    const size = Size(400, 800);
    const origin = Offset(360, 40);

    final startPath = const ThemeRevealClipper(
      origin: origin,
      progress: 0.0,
      suckIn: true,
    ).getClip(size);
    expect(startPath.contains(const Offset(10, 790)), isTrue);
    expect(startPath.contains(origin), isTrue);

    final midPath = const ThemeRevealClipper(
      origin: origin,
      progress: 0.5,
      suckIn: true,
    ).getClip(size);
    expect(midPath.contains(origin), isTrue);
    expect(midPath.contains(const Offset(10, 790)), isFalse);

    final endPath = const ThemeRevealClipper(
      origin: origin,
      progress: 1.0,
      suckIn: true,
    ).getClip(size);
    expect(endPath.getBounds().width, closeTo(0.0, 0.01));
    expect(endPath.getBounds().height, closeTo(0.0, 0.01));
  });

  test('ThemeRevealClipper expands dark hole from origin on Light -> Dark', () {
    const size = Size(400, 800);
    const origin = Offset(360, 40);

    final startPath = const ThemeRevealClipper(
      origin: origin,
      progress: 0.0,
      suckIn: false,
    ).getClip(size);
    expect(startPath.contains(const Offset(10, 790)), isTrue);
    expect(startPath.contains(const Offset(200, 400)), isTrue);

    final midPath = const ThemeRevealClipper(
      origin: origin,
      progress: 0.5,
      suckIn: false,
    ).getClip(size);
    // Origin is punched out of the light snapshot (revealing dark underneath)
    expect(midPath.contains(origin), isFalse);
    // Far corner is still covered by light snapshot
    expect(midPath.contains(const Offset(10, 790)), isTrue);

    final endPath = const ThemeRevealClipper(
      origin: origin,
      progress: 1.0,
      suckIn: false,
    ).getClip(size);
    expect(endPath.contains(const Offset(10, 790)), isFalse);
    expect(endPath.contains(origin), isFalse);
  });
}
