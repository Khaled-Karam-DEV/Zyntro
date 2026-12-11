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

    // Switch back to English and open Categories tab
    await tester.tap(find.byKey(const Key('locale_toggle_btn')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Categories'));
    await tester.pumpAndSettle();

    expect(find.text('Departments'), findsOneWidget);
    expect(find.text('All departments'), findsOneWidget);
    expect(find.text('Flash deals'), findsNothing);

    await tester.scrollUntilVisible(
      find.text('Page 1 of 1'),
      300.0,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.pumpAndSettle();
    expect(find.text('Page 1 of 1'), findsOneWidget);
    expect(find.text('Previous'), findsOneWidget);
    expect(find.text('Next'), findsOneWidget);

    // Open Account/OTP tab
    await tester.tap(find.text('Account'));
    await tester.pumpAndSettle();

    expect(find.text('Sign in to Zyntro'), findsOneWidget);
    expect(find.text('SMS OTP'), findsOneWidget);
  });
}
