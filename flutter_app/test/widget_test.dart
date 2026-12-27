import 'package:flutter_test/flutter_test.dart';
import 'package:agypocket_app/main.dart';

void main() {
  testWidgets('AgyPocketApp renders pairing screen by default', (WidgetTester tester) async {
    await tester.pumpWidget(const AgyPocketApp());
    expect(find.text('AgyPocket'), findsOneWidget);
  });
}
