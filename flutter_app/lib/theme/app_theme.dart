import 'package:flutter/material.dart';

@immutable
class AgyPocketColors extends ThemeExtension<AgyPocketColors> {
  const AgyPocketColors({
    required this.isDark,
    required this.bg,
    required this.chatBg,
    required this.surface,
    required this.surfaceRaised,
    required this.surfaceSubtle,
    required this.surfaceHover,
    required this.border,
    required this.borderStrong,
    required this.shadowColor,
    required this.textPrimary,
    required this.textSecondary,
    required this.textMuted,
    required this.accent,
    required this.accentInk,
    required this.accentSoft,
    required this.accentBorder,
    required this.userBubble,
    required this.userBubbleText,
    required this.codeBg,
    required this.codeHeaderBg,
    required this.codeText,
    required this.inlineCodeBg,
    required this.statusOk,
    required this.statusWarn,
    required this.statusErr,
    required this.btnPrimaryBg,
    required this.btnPrimaryFg,
  });

  final bool isDark;
  final Color bg;
  final Color chatBg;
  final Color surface;
  final Color surfaceRaised;
  final Color surfaceSubtle;
  final Color surfaceHover;
  final Color border;
  final Color borderStrong;
  final Color shadowColor;
  final Color textPrimary;
  final Color textSecondary;
  final Color textMuted;
  final Color accent;
  final Color accentInk;
  final Color accentSoft;
  final Color accentBorder;
  final Color userBubble;
  final Color userBubbleText;
  final Color codeBg;
  final Color codeHeaderBg;
  final Color codeText;
  final Color inlineCodeBg;
  final Color statusOk;
  final Color statusWarn;
  final Color statusErr;
  final Color btnPrimaryBg;
  final Color btnPrimaryFg;

  static const light = AgyPocketColors(
    isDark: false,
    bg: Color(0xFFF6F7F9),
    chatBg: Color(0xFFFFFFFF),
    surface: Color(0xFFFFFFFF),
    surfaceRaised: Color(0xFFF0F1F4),
    surfaceSubtle: Color(0xFFF5F6F8),
    surfaceHover: Color(0xFFE9EBEF),
    border: Color(0x0F111317),
    borderStrong: Color(0x1C111317),
    shadowColor: Color(0x14111317),
    textPrimary: Color(0xFF111317),
    textSecondary: Color(0xFF545B66),
    textMuted: Color(0xFF8A919E),
    accent: Color(0xFF0D9488),
    accentInk: Color(0xFFFFFFFF),
    accentSoft: Color(0x140D9488),
    accentBorder: Color(0x3D0D9488),
    userBubble: Color(0xFFF0F1F4),
    userBubbleText: Color(0xFF111317),
    codeBg: Color(0xFF15181E),
    codeHeaderBg: Color(0xFF1E222B),
    codeText: Color(0xFFE6E9EF),
    inlineCodeBg: Color(0xFFF0F1F4),
    statusOk: Color(0xFF10B981),
    statusWarn: Color(0xFFD97706),
    statusErr: Color(0xFFDC2626),
    btnPrimaryBg: Color(0xFF111317),
    btnPrimaryFg: Color(0xFFFFFFFF),
  );

  static const dark = AgyPocketColors(
    isDark: true,
    bg: Color(0xFF0F1115),
    chatBg: Color(0xFF111318),
    surface: Color(0xFF181B21),
    surfaceRaised: Color(0xFF22262F),
    surfaceSubtle: Color(0xFF1C2028),
    surfaceHover: Color(0xFF282D38),
    border: Color(0x12FFFFFF),
    borderStrong: Color(0x21FFFFFF),
    shadowColor: Colors.transparent,
    textPrimary: Color(0xFFF3F4F6),
    textSecondary: Color(0xFFA0A7B4),
    textMuted: Color(0xFF6B7280),
    accent: Color(0xFF2DD4BF),
    accentInk: Color(0xFF081413),
    accentSoft: Color(0x1E2DD4BF),
    accentBorder: Color(0x472DD4BF),
    userBubble: Color(0xFF232833),
    userBubbleText: Color(0xFFF3F4F6),
    codeBg: Color(0xFF0B0D11),
    codeHeaderBg: Color(0xFF141820),
    codeText: Color(0xFFE5E7EB),
    inlineCodeBg: Color(0xFF232833),
    statusOk: Color(0xFF34D399),
    statusWarn: Color(0xFFFBBF24),
    statusErr: Color(0xFFF87171),
    btnPrimaryBg: Color(0xFFF3F4F6),
    btnPrimaryFg: Color(0xFF111317),
  );

  static AgyPocketColors of(BuildContext context) {
    return Theme.of(context).extension<AgyPocketColors>() ?? light;
  }

  @override
  AgyPocketColors copyWith() => this;

  @override
  AgyPocketColors lerp(ThemeExtension<AgyPocketColors>? other, double t) {
    if (other is! AgyPocketColors) return this;
    return t < 0.5 ? this : other;
  }
}

class AgyPocketTheme {
  static const TextStyle monoCodeStyle = TextStyle(
    fontFamily: 'monospace',
    fontSize: 12.5,
    height: 1.55,
    fontFeatures: [FontFeature.tabularFigures()],
  );

  static const TextStyle monoSmallStyle = TextStyle(
    fontFamily: 'monospace',
    fontSize: 11.5,
    height: 1.4,
    fontFeatures: [FontFeature.tabularFigures()],
  );

  static ThemeData build({required bool dark}) {
    final c = dark ? AgyPocketColors.dark : AgyPocketColors.light;
    final colorScheme = dark
        ? ColorScheme.dark(
            primary: c.accent,
            onPrimary: c.accentInk,
            secondary: c.textSecondary,
            surface: c.surface,
            onSurface: c.textPrimary,
            outline: c.borderStrong,
            error: c.statusErr,
          )
        : ColorScheme.light(
            primary: c.accent,
            onPrimary: c.accentInk,
            secondary: c.textSecondary,
            surface: c.surface,
            onSurface: c.textPrimary,
            outline: c.borderStrong,
            error: c.statusErr,
          );

    return ThemeData(
      useMaterial3: true,
      brightness: dark ? Brightness.dark : Brightness.light,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: c.bg,
      dividerColor: c.border,
      splashFactory: InkRipple.splashFactory,
      extensions: [c],
    );
  }
}
