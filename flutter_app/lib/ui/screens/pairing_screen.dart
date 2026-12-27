import 'package:flutter/material.dart';

import '../../theme/app_theme.dart';
import '../components/status_components.dart';

class PairingScreen extends StatefulWidget {
  const PairingScreen({
    super.key,
    required this.isDarkTheme,
    required this.serverInput,
    required this.pinInput,
    required this.errorMessage,
    required this.isPairing,
    required this.onToggleTheme,
    required this.onServerInputChange,
    required this.onPinInputChange,
    required this.onScanQrClick,
    required this.onSubmitClick,
  });

  final bool isDarkTheme;
  final String serverInput;
  final String pinInput;
  final String errorMessage;
  final bool isPairing;
  final VoidCallback onToggleTheme;
  final ValueChanged<String> onServerInputChange;
  final ValueChanged<String> onPinInputChange;
  final VoidCallback onScanQrClick;
  final VoidCallback onSubmitClick;

  @override
  State<PairingScreen> createState() => _PairingScreenState();
}

class _PairingScreenState extends State<PairingScreen> {
  late final TextEditingController _serverCtrl;
  late final TextEditingController _pinCtrl;

  @override
  void initState() {
    super.initState();
    _serverCtrl = TextEditingController(text: widget.serverInput);
    _pinCtrl = TextEditingController(text: widget.pinInput);
  }

  @override
  void didUpdateWidget(covariant PairingScreen oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (_serverCtrl.text != widget.serverInput) {
      _serverCtrl.value = TextEditingValue(
        text: widget.serverInput,
        selection: TextSelection.collapsed(offset: widget.serverInput.length),
      );
    }
    if (_pinCtrl.text != widget.pinInput) {
      _pinCtrl.value = TextEditingValue(
        text: widget.pinInput,
        selection: TextSelection.collapsed(offset: widget.pinInput.length),
      );
    }
  }

  @override
  void dispose() {
    _serverCtrl.dispose();
    _pinCtrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Scaffold(
      backgroundColor: c.bg,
      body: Stack(
        children: [
          SafeArea(
            child: Center(
              child: SingleChildScrollView(
                padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 32),
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    const BrandMark(size: 52),
                    const SizedBox(height: 16),
                    Text(
                      'AgyPocket',
                      style: TextStyle(
                        color: c.textPrimary,
                        fontSize: 24,
                        fontWeight: FontWeight.w600,
                        letterSpacing: -0.3,
                      ),
                    ),
                    const SizedBox(height: 6),
                    Text(
                      '扫码或输入配对码，连接电脑端 Antigravity',
                      textAlign: TextAlign.center,
                      style: TextStyle(color: c.textSecondary, fontSize: 14),
                    ),
                    const SizedBox(height: 28),
                    ConstrainedBox(
                      constraints: const BoxConstraints(maxWidth: 380),
                      child: Container(
                        padding: const EdgeInsets.all(22),
                        decoration: BoxDecoration(
                          color: c.surface,
                          borderRadius: BorderRadius.circular(16),
                          border: c.isDark ? Border.all(color: c.border) : null,
                          boxShadow: c.isDark
                              ? null
                              : [
                                  BoxShadow(
                                    color: c.shadowColor,
                                    blurRadius: 10,
                                    offset: const Offset(0, 3),
                                  ),
                                ],
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            SizedBox(
                              height: 50,
                              child: FilledButton.icon(
                                onPressed: widget.isPairing ? null : widget.onScanQrClick,
                                style: FilledButton.styleFrom(
                                  backgroundColor: c.btnPrimaryBg,
                                  foregroundColor: c.btnPrimaryFg,
                                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                                ),
                                icon: const Icon(Icons.qr_code_scanner_rounded, size: 19),
                                label: const Text(
                                  '扫码一键连接',
                                  style: TextStyle(fontSize: 15, fontWeight: FontWeight.w500),
                                ),
                              ),
                            ),
                            const SizedBox(height: 16),
                            Row(
                              children: [
                                Expanded(child: Divider(color: c.border, thickness: 0.8)),
                                Padding(
                                  padding: const EdgeInsets.symmetric(horizontal: 12),
                                  child: Text('或手动配对', style: TextStyle(color: c.textMuted, fontSize: 12)),
                                ),
                                Expanded(child: Divider(color: c.border, thickness: 0.8)),
                              ],
                            ),
                            const SizedBox(height: 16),
                            Text(
                              '电脑端局域网地址',
                              style: TextStyle(color: c.textSecondary, fontSize: 12.5, fontWeight: FontWeight.w500),
                            ),
                            const SizedBox(height: 6),
                            Container(
                              height: 48,
                              padding: const EdgeInsets.symmetric(horizontal: 14),
                              decoration: BoxDecoration(
                                color: c.surfaceRaised,
                                borderRadius: BorderRadius.circular(12),
                              ),
                              child: Row(
                                children: [
                                  Icon(Icons.lan_outlined, color: c.textMuted, size: 18),
                                  const SizedBox(width: 10),
                                  Expanded(
                                    child: TextField(
                                      controller: _serverCtrl,
                                      onChanged: widget.onServerInputChange,
                                      keyboardType: TextInputType.url,
                                      textInputAction: TextInputAction.next,
                                      style: TextStyle(
                                        fontFamily: 'monospace',
                                        fontSize: 14,
                                        color: c.textPrimary,
                                      ),
                                      decoration: InputDecoration(
                                        border: InputBorder.none,
                                        isDense: true,
                                        hintText: '192.168.x.x:18765',
                                        hintStyle: TextStyle(
                                          fontFamily: 'monospace',
                                          fontSize: 14,
                                          color: c.textMuted,
                                        ),
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                            ),
                            const SizedBox(height: 16),
                            Text(
                              '6 位配对码',
                              style: TextStyle(color: c.textSecondary, fontSize: 12.5, fontWeight: FontWeight.w500),
                            ),
                            const SizedBox(height: 6),
                            Container(
                              height: 52,
                              padding: const EdgeInsets.symmetric(horizontal: 14),
                              decoration: BoxDecoration(
                                color: c.surfaceRaised,
                                borderRadius: BorderRadius.circular(12),
                              ),
                              alignment: Alignment.center,
                              child: TextField(
                                controller: _pinCtrl,
                                onChanged: widget.onPinInputChange,
                                keyboardType: TextInputType.number,
                                textAlign: TextAlign.center,
                                textInputAction: TextInputAction.done,
                                onSubmitted: (_) => widget.onSubmitClick(),
                                style: TextStyle(
                                  fontFamily: 'monospace',
                                  fontSize: 22,
                                  fontWeight: FontWeight.w600,
                                  letterSpacing: 8,
                                  color: c.textPrimary,
                                  fontFeatures: const [FontFeature.tabularFigures()],
                                ),
                                decoration: InputDecoration(
                                  border: InputBorder.none,
                                  isDense: true,
                                  hintText: '000000',
                                  hintStyle: TextStyle(
                                    fontFamily: 'monospace',
                                    fontSize: 22,
                                    letterSpacing: 8,
                                    color: c.textMuted.withValues(alpha: 0.65),
                                  ),
                                ),
                              ),
                            ),
                            if (widget.errorMessage.trim().isNotEmpty) ...[
                              const SizedBox(height: 12),
                              Text(
                                widget.errorMessage,
                                style: TextStyle(color: c.statusErr, fontSize: 12.5, height: 1.4),
                              ),
                            ],
                            const SizedBox(height: 16),
                            SizedBox(
                              height: 46,
                              child: FilledButton(
                                onPressed: widget.isPairing ? null : widget.onSubmitClick,
                                style: FilledButton.styleFrom(
                                  backgroundColor: c.surfaceRaised,
                                  foregroundColor: c.textPrimary,
                                  shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                                ),
                                child: widget.isPairing
                                    ? Row(
                                        mainAxisAlignment: MainAxisAlignment.center,
                                        children: [
                                          SizedBox(
                                            width: 18,
                                            height: 18,
                                            child: CircularProgressIndicator(strokeWidth: 2, color: c.textPrimary),
                                          ),
                                          const SizedBox(width: 8),
                                          const Text('正在连接…', style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w500)),
                                        ],
                                      )
                                    : const Text('连接电脑端', style: TextStyle(fontSize: 14.5, fontWeight: FontWeight.w500)),
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
          Positioned(
            top: MediaQuery.of(context).padding.top + 8,
            right: 12,
            child: TopBarActionButton(
              icon: widget.isDarkTheme ? Icons.light_mode_outlined : Icons.dark_mode_outlined,
              tooltip: widget.isDarkTheme ? '切换为浅色主题' : '切换为深色主题',
              onPressed: widget.onToggleTheme,
            ),
          ),
        ],
      ),
    );
  }
}
