import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:zyntro_mobile/data/mock_catalog.dart';

const _photosUrl = String.fromEnvironment('DEMO_PHOTOS_URL');

void main() {
  test('demo products have no photo link unless DEMO_PHOTOS_URL is set', () {
    expect(mockProducts.every((p) => p.imageUrl == null), isTrue);
  }, skip: _photosUrl.isNotEmpty);

  test('every demo product links to its own bundled photo', () {
    final files = mockProducts.map((p) {
      expect(p.imageUrl, startsWith('$_photosUrl/'), reason: p.id);
      return p.imageUrl!.substring(_photosUrl.length + 1);
    }).toSet();

    expect(files, hasLength(mockProducts.length));
    for (final file in files) {
      expect(File('web/demo-products/$file').existsSync(), isTrue, reason: file);
    }
  }, skip: _photosUrl.isEmpty);
}