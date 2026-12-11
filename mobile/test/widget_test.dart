import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:zyntro_mobile/main.dart';

void main() {
  testWidgets('Zyntro mobile renders home, toggles theme/RTL, and opens Account/OTP tab',
      (WidgetTester tester) async {
    await tester.pumpWidget(const ZyntroApp());
    await tester.pumpAndSettle();

    expect(find.text('Zyntro'), findsOneWidget);
    expect(find.text('Smarter tech.\nElevated living.'), findsOneWidget);
    expect(find.text('Flash deals'), findsOneWidget);
    expect(find.text('Browse categories'), findsOneWidget);

    // Toggle Dark mode
    await tester.tap(find.byKey(const Key('theme_toggle_btn')));
    await tester.pumpAndSettle();

    // Toggle Arabic RTL
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    expect(find.text('تصفح حسب القسم'), findsOneWidget);

    // Switch back to English and open Account/OTP tab
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Account'));
    await tester.pumpAndSettle();

    expect(find.text('Sign in to Zyntro'), findsOneWidget);
    expect(find.text('SMS OTP'), findsOneWidget);
  });
}
