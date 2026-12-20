import 'package:flutter/material.dart';
import '../../core/network/zyntro_api_client.dart';
import '../../core/network/zyntro_commerce_api.dart';
import '../../core/state/app_state.dart';
import '../../core/theme/zyntro_theme.dart';

class AddressBookScreen extends StatefulWidget {
  const AddressBookScreen({
    super.key,
    required this.appState,
    this.apiClient,
    this.pickMode = false,
  });

  final AppState appState;
  final ZyntroApiClient? apiClient;
  final bool pickMode;

  @override
  State<AddressBookScreen> createState() => _AddressBookScreenState();
}

class _AddressBookScreenState extends State<AddressBookScreen> {
  late final ZyntroApiClient _api;
  late final bool _ownsApi;
  List<UserAddressModel> _addresses = const [];
  List<GovernorateZonesModel> _govs = const [];
  bool _loading = true;
  bool _saving = false;
  bool _showForm = false;

  late final TextEditingController _labelCtrl;
  final _nameCtrl = TextEditingController();
  final _phoneCtrl = TextEditingController();
  final _streetCtrl = TextEditingController();
  final _buildingCtrl = TextEditingController();
  String? _govCode;
  String? _zoneId;

  @override
  void initState() {
    super.initState();
    _ownsApi = widget.apiClient == null;
    _api = widget.apiClient ?? ZyntroApiClient();
    _labelCtrl = TextEditingController(text: widget.appState.isArabic ? 'المنزل' : 'Home');
    _nameCtrl.text = widget.appState.session?.fullName ?? '';
    _phoneCtrl.text = widget.appState.session?.phone ?? '';
    _load();
  }

  @override
  void dispose() {
    _labelCtrl.dispose();
    _nameCtrl.dispose();
    _phoneCtrl.dispose();
    _streetCtrl.dispose();
    _buildingCtrl.dispose();
    if (_ownsApi) _api.close();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final results = await Future.wait([
        _api.runWithRefresh(widget.appState, (t) => _api.fetchUserAddresses(t)),
        _api.fetchDeliveryZones(locale: widget.appState.locale.languageCode),
      ]);
      if (!mounted) return;
      final addrs = results[0] as List<UserAddressModel>;
      final zonesResp = results[1] as DeliveryZonesResponseModel;
      setState(() {
        _addresses = addrs;
        _govs = zonesResp.governorates;
        if (_govs.isNotEmpty && _govCode == null) {
          _govCode = _govs.first.code;
          _zoneId = _govs.first.zones.isNotEmpty ? _govs.first.zones.first.id : null;
        }
        if (addrs.isEmpty) _showForm = true;
      });
    } catch (_) {
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _save() async {
    if (_govCode == null || _zoneId == null) return;
    if (_nameCtrl.text.trim().isEmpty || _phoneCtrl.text.trim().isEmpty || _streetCtrl.text.trim().isEmpty) {
      return;
    }
    final gov = _govs.firstWhere((g) => g.code == _govCode, orElse: () => _govs.first);
    final zone = gov.zones.firstWhere((z) => z.id == _zoneId, orElse: () => gov.zones.first);

    setState(() => _saving = true);
    try {
      final created = await _api.createAddress(widget.appState, {
        'label': _labelCtrl.text.trim().isEmpty ? 'Home' : _labelCtrl.text.trim(),
        'recipientName': _nameCtrl.text.trim(),
        'phone': _phoneCtrl.text.trim(),
        'governorate': gov.name,
        'governorateCode': gov.code,
        'zoneId': zone.id,
        'city': gov.name,
        'area': zone.name,
        'streetAddress': _streetCtrl.text.trim(),
        'buildingFloorApt': _buildingCtrl.text.trim().isEmpty ? null : _buildingCtrl.text.trim(),
        'isDefault': _addresses.isEmpty,
      });
      if (!mounted) return;
      if (widget.pickMode) {
        Navigator.of(context).pop(created);
        return;
      }
      _streetCtrl.clear();
      _buildingCtrl.clear();
      setState(() {
        _addresses = [created, ..._addresses];
        _showForm = false;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isAr = widget.appState.isArabic;
    final currentGov = _govs.isEmpty
        ? null
        : _govs.firstWhere((g) => g.code == _govCode, orElse: () => _govs.first);

    return Scaffold(
      appBar: AppBar(
        title: Text(isAr ? 'العناوين المحفوظة' : 'Saved Addresses'),
        actions: [
          IconButton(
            onPressed: () => setState(() => _showForm = !_showForm),
            icon: Icon(_showForm ? Icons.close_rounded : Icons.add_rounded),
          ),
        ],
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(16),
              children: [
                if (_showForm && currentGov != null) ...[
                  Container(
                    padding: const EdgeInsets.all(14),
                    decoration: BoxDecoration(
                      color: Theme.of(context).cardColor,
                      borderRadius: BorderRadius.circular(ZyntroRadii.card),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        TextField(
                          controller: _labelCtrl,
                          decoration: InputDecoration(
                            labelText: isAr ? 'التسمية (المنزل / العمل)' : 'Label (Home / Work)',
                          ),
                        ),
                        const SizedBox(height: 8),
                        TextField(
                          controller: _nameCtrl,
                          decoration: InputDecoration(labelText: isAr ? 'اسم المستلم' : 'Recipient Name'),
                        ),
                        const SizedBox(height: 8),
                        TextField(
                          controller: _phoneCtrl,
                          keyboardType: TextInputType.phone,
                          textDirection: TextDirection.ltr,
                          decoration: InputDecoration(
                            labelText: isAr ? 'رقم الهاتف (+2010XXXXXXXX)' : 'Phone (+2010XXXXXXXX)',
                          ),
                        ),
                        const SizedBox(height: 8),
                        DropdownButtonFormField<String>(
                          initialValue: currentGov.code,
                          decoration: InputDecoration(labelText: isAr ? 'المحافظة' : 'Governorate'),
                          items: _govs
                              .map((g) => DropdownMenuItem(value: g.code, child: Text(g.name)))
                              .toList(),
                          onChanged: (v) {
                            if (v == null) return;
                            final nextGov = _govs.firstWhere((g) => g.code == v);
                            setState(() {
                              _govCode = v;
                              _zoneId = nextGov.zones.isNotEmpty ? nextGov.zones.first.id : null;
                            });
                          },
                        ),
                        const SizedBox(height: 8),
                        DropdownButtonFormField<String>(
                          initialValue: _zoneId,
                          decoration: InputDecoration(labelText: isAr ? 'المنطقة' : 'Area'),
                          items: currentGov.zones
                              .map((z) => DropdownMenuItem(value: z.id, child: Text(z.name)))
                              .toList(),
                          onChanged: (v) => setState(() => _zoneId = v),
                        ),
                        const SizedBox(height: 8),
                        TextField(
                          controller: _streetCtrl,
                          decoration: InputDecoration(labelText: isAr ? 'اسم الشارع' : 'Street Address'),
                        ),
                        const SizedBox(height: 8),
                        TextField(
                          controller: _buildingCtrl,
                          decoration: InputDecoration(labelText: isAr ? 'العمارة / الدور / الشقة' : 'Building / Floor / Apt'),
                        ),
                        const SizedBox(height: 12),
                        ElevatedButton(
                          onPressed: _saving ? null : _save,
                          child: Text(isAr ? 'حفظ العنوان' : 'Save Address'),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 16),
                ],
                ..._addresses.map(
                  (a) => Padding(
                    padding: const EdgeInsets.only(bottom: 10),
                    child: InkWell(
                      onTap: widget.pickMode ? () => Navigator.of(context).pop(a) : null,
                      borderRadius: BorderRadius.circular(ZyntroRadii.card),
                      child: Container(
                        padding: const EdgeInsets.all(14),
                        decoration: BoxDecoration(
                          color: Theme.of(context).cardColor,
                          borderRadius: BorderRadius.circular(ZyntroRadii.card),
                        ),
                        child: Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Icon(Icons.location_on_outlined, color: ZyntroColors.primary),
                            const SizedBox(width: 10),
                            Expanded(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    '${a.label}${a.recipientName != null ? " — ${a.recipientName}" : ""}',
                                    style: const TextStyle(fontWeight: FontWeight.w700),
                                  ),
                                  const SizedBox(height: 2),
                                  Text(
                                    '${a.governorate}${a.area != null ? "${isAr ? "، " : ", "}${a.area}" : ""}${a.streetAddress != null ? " — ${a.streetAddress}" : ""}',
                                    style: const TextStyle(fontSize: 12.5),
                                  ),
                                  if (a.phone != null)
                                    Directionality(
                                      textDirection: TextDirection.ltr,
                                      child: Text(a.phone!, style: const TextStyle(fontSize: 12)),
                                    ),
                                ],
                              ),
                            ),
                            if (!widget.pickMode)
                              IconButton(
                                icon: const Icon(Icons.delete_outline_rounded, size: 20),
                                onPressed: () async {
                                  await _api.deleteAddress(widget.appState, a.id);
                                  if (!mounted) return;
                                  setState(() => _addresses = _addresses.where((x) => x.id != a.id).toList());
                                },
                              ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ),
    );
  }
}
