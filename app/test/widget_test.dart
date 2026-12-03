import 'package:flutter_test/flutter_test.dart';
import 'package:uditchat/main.dart';

void main() {
  testWidgets('Arranca en la pantalla de conexion', (tester) async {
    await tester.pumpWidget(const UditChatApp());

    expect(find.text('Entrar'), findsOneWidget);
    expect(find.text(servidorPorDefecto), findsOneWidget);
  });
}
