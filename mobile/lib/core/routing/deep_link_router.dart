enum DeepLinkKind { product, search, order }

class DeepLinkTarget {
  const DeepLinkTarget.product(this.value) : kind = DeepLinkKind.product;
  const DeepLinkTarget.search(this.value) : kind = DeepLinkKind.search;
  const DeepLinkTarget.order(this.value) : kind = DeepLinkKind.order;

  final DeepLinkKind kind;
  final String value;
}

class DeepLinkRouter {
  static final RegExp _slugPattern = RegExp(r'^[a-z0-9]+(?:-[a-z0-9]+)*$');
  static final RegExp _uuidPattern = RegExp(
    r'^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$',
  );

  static DeepLinkTarget? parse(String? rawUri) {
    if (rawUri == null) return null;
    final trimmed = rawUri.trim();
    if (trimmed.isEmpty || trimmed == '/' || trimmed.length > 512) return null;

    final Uri? uri = Uri.tryParse(trimmed);
    if (uri == null) return null;

    final scheme = uri.scheme.toLowerCase();
    final List<String> segments;
    if (scheme == 'zyntro') {
      final host = uri.host.trim().toLowerCase();
      segments = <String>[
        if (host.isNotEmpty) host,
        ...uri.pathSegments.where((s) => s.isNotEmpty),
      ];
    } else if (scheme == 'https' || scheme.isEmpty) {
      segments = uri.pathSegments.where((s) => s.isNotEmpty).toList();
    } else {
      return null;
    }

    if (segments.isEmpty) return null;
    final head = segments.first.toLowerCase();

    if (head == 'products' && segments.length == 2) {
      final slug = segments[1].trim().toLowerCase();
      if (_slugPattern.hasMatch(slug) && slug.length <= 160) {
        return DeepLinkTarget.product(slug);
      }
      return null;
    }

    if (head == 'search') {
      final q = (uri.queryParameters['q'] ?? '').trim();
      if (q.length <= 120) {
        return DeepLinkTarget.search(q);
      }
      return null;
    }

    if (head == 'orders' && segments.length == 2) {
      final orderId = segments[1].trim();
      if (_uuidPattern.hasMatch(orderId)) {
        return DeepLinkTarget.order(orderId);
      }
      return null;
    }

    return null;
  }
}
