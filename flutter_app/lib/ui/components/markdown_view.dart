import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../theme/app_theme.dart';

sealed class _MdBlock {
  const _MdBlock();
}

class _MdHeading extends _MdBlock {
  const _MdHeading(this.level, this.text);
  final int level;
  final String text;
}

class _MdDivider extends _MdBlock {
  const _MdDivider();
}

class _MdParagraph extends _MdBlock {
  const _MdParagraph(this.text);
  final String text;
}

class _BulletItem {
  const _BulletItem({required this.text, this.indent = 0, this.checked});
  final String text;
  final int indent;
  final bool? checked;
}

class _MdBulletList extends _MdBlock {
  const _MdBulletList(this.items);
  final List<_BulletItem> items;
}

class _MdOrderedList extends _MdBlock {
  const _MdOrderedList(this.items);
  final List<(String, String)> items;
}

class _MdQuote extends _MdBlock {
  const _MdQuote(this.text, {this.alertType});
  final String text;
  final String? alertType;
}

class _MdTable extends _MdBlock {
  const _MdTable(this.headers, this.rows);
  final List<String> headers;
  final List<List<String>> rows;
}

class _MdCodeBlock extends _MdBlock {
  const _MdCodeBlock(this.language, this.code);
  final String language;
  final String code;
}

final _fenceRe = RegExp(r'^(`{3,}|~{3,})(.*)$');
final _hrRe = RegExp(r'^(?:---+|\*\*\*+|___+)$');
final _headingRe = RegExp(r'^(#{1,4})\s+(.+)$');
final _quoteRe = RegExp(r'^>\s?(.*)$');
final _alertTagRe = RegExp(r'^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]$', caseSensitive: false);
final _bulletRe = RegExp(r'^(\s*)[-*+]\s+(.+)$');
final _taskPrefixRe = RegExp(r'^\[([ xX])\]\s+(.+)$');
final _orderedRe = RegExp(r'^\s*(\d+\.)\s+(.+)$');
final _tableSepRe = RegExp(r'^\s*\|?(?:\s*:?-{2,}:?\s*\|)+\s*:?-{2,}:?\s*\|?\s*$');

List<String> _splitTableRow(String row) {
  var s = row.trim();
  if (s.startsWith('|')) s = s.substring(1);
  if (s.endsWith('|')) s = s.substring(0, s.length - 1);
  return s.split('|').map((c) => c.trim()).toList();
}

List<_MdBlock> _parseBlocks(String source) {
  final lines = source.replaceAll('\r\n', '\n').split('\n');
  final blocks = <_MdBlock>[];
  var i = 0;

  while (i < lines.length) {
    final line = lines[i];
    final trimmed = line.trim();
    if (trimmed.isEmpty) {
      i++;
      continue;
    }

    final fence = _fenceRe.firstMatch(trimmed);
    if (fence != null) {
      final marker = fence.group(1)!;
      final lang = (fence.group(2) ?? '').trim();
      final codeLines = <String>[];
      i++;
      while (i < lines.length && !lines[i].trim().startsWith(marker.substring(0, 3))) {
        codeLines.add(lines[i]);
        i++;
      }
      if (i < lines.length) i++;
      blocks.add(_MdCodeBlock(lang, codeLines.join('\n')));
      continue;
    }

    if (_hrRe.hasMatch(trimmed)) {
      blocks.add(const _MdDivider());
      i++;
      continue;
    }

    final heading = _headingRe.firstMatch(trimmed);
    if (heading != null) {
      blocks.add(_MdHeading(heading.group(1)!.length, heading.group(2)!.trim()));
      i++;
      continue;
    }

    if (trimmed.contains('|') && i + 1 < lines.length && _tableSepRe.hasMatch(lines[i + 1])) {
      final headers = _splitTableRow(line);
      i += 2;
      final rows = <List<String>>[];
      while (i < lines.length && lines[i].trim().isNotEmpty && lines[i].contains('|')) {
        rows.add(_splitTableRow(lines[i]));
        i++;
      }
      blocks.add(_MdTable(headers, rows));
      continue;
    }

    if (_quoteRe.hasMatch(trimmed)) {
      final qLines = <String>[];
      while (i < lines.length) {
        final qm = _quoteRe.firstMatch(lines[i].trim());
        if (qm == null) break;
        qLines.add(qm.group(1) ?? '');
        i++;
      }
      String? alertType;
      if (qLines.isNotEmpty) {
        final am = _alertTagRe.firstMatch(qLines.first.trim());
        if (am != null) {
          alertType = am.group(1)!.toUpperCase();
          qLines.removeAt(0);
        }
      }
      blocks.add(_MdQuote(qLines.join('\n'), alertType: alertType));
      continue;
    }

    if (_bulletRe.hasMatch(line)) {
      final items = <_BulletItem>[];
      while (i < lines.length) {
        final bm = _bulletRe.firstMatch(lines[i]);
        if (bm == null) break;
        final indent = ((bm.group(1)?.length ?? 0) ~/ 2).clamp(0, 3);
        final rawBody = (bm.group(2) ?? '').trim();
        final tm = _taskPrefixRe.firstMatch(rawBody);
        if (tm != null) {
          items.add(_BulletItem(
            text: tm.group(2)!.trim(),
            indent: indent,
            checked: tm.group(1)!.toLowerCase() == 'x',
          ));
        } else {
          items.add(_BulletItem(text: rawBody, indent: indent));
        }
        i++;
      }
      blocks.add(_MdBulletList(items));
      continue;
    }

    if (_orderedRe.hasMatch(line)) {
      final items = <(String, String)>[];
      while (i < lines.length) {
        final om = _orderedRe.firstMatch(lines[i]);
        if (om == null) break;
        items.add((om.group(1)!, om.group(2)!.trim()));
        i++;
      }
      blocks.add(_MdOrderedList(items));
      continue;
    }

    final paraLines = <String>[];
    while (i < lines.length) {
      final l = lines[i];
      final t = l.trim();
      if (t.isEmpty ||
          _fenceRe.hasMatch(t) ||
          _hrRe.hasMatch(t) ||
          _headingRe.hasMatch(t) ||
          _quoteRe.hasMatch(t) ||
          _bulletRe.hasMatch(l) ||
          _orderedRe.hasMatch(l) ||
          (t.contains('|') && i + 1 < lines.length && _tableSepRe.hasMatch(lines[i + 1]))) {
        break;
      }
      paraLines.add(l);
      i++;
    }
    if (paraLines.isNotEmpty) {
      blocks.add(_MdParagraph(paraLines.join('\n')));
    } else {
      i++;
    }
  }
  return blocks;
}

final _inlineTokenRe = RegExp(
  r'`([^`\n]+)`|\*\*\*([^*\n]+)\*\*\*|\*\*([^*]+)\*\*|~~([^~\n]+)~~|\[([^\]]+)\]\((https?://[^\s)]+)\)|\[([^\]]+)\]\(((?:file|conversation)://[^\s)]+)\)|\*([^*\n]+)\*',
);

List<InlineSpan> _buildInlineSpans(String text, AgyPocketColors c, TextStyle baseStyle, [int depth = 0]) {
  final spans = <InlineSpan>[];
  var cursor = 0;

  for (final m in _inlineTokenRe.allMatches(text)) {
    if (m.start > cursor) {
      spans.add(TextSpan(text: text.substring(cursor, m.start)));
    }
    final inlineCode = m.group(1);
    final boldItalic = m.group(2);
    final bold = m.group(3);
    final strike = m.group(4);
    final linkLabel = m.group(5);
    final fileLabel = m.group(7);
    final italic = m.group(9);

    if (inlineCode != null) {
      spans.add(TextSpan(
        text: ' $inlineCode ',
        style: TextStyle(
          fontFamily: 'monospace',
          fontSize: (baseStyle.fontSize ?? 15) - 2.0,
          backgroundColor: c.inlineCodeBg,
          color: c.textPrimary,
        ),
      ));
    } else if (boldItalic != null) {
      final st = baseStyle.copyWith(fontWeight: FontWeight.w600, fontStyle: FontStyle.italic);
      spans.add(TextSpan(
        style: st,
        children: depth < 2 ? _buildInlineSpans(boldItalic, c, st, depth + 1) : [TextSpan(text: boldItalic)],
      ));
    } else if (bold != null) {
      final st = baseStyle.copyWith(fontWeight: FontWeight.w600, color: c.textPrimary);
      spans.add(TextSpan(
        style: st,
        children: depth < 2 ? _buildInlineSpans(bold, c, st, depth + 1) : [TextSpan(text: bold)],
      ));
    } else if (strike != null) {
      final st = baseStyle.copyWith(color: c.textMuted, decoration: TextDecoration.lineThrough);
      spans.add(TextSpan(
        style: st,
        children: depth < 2 ? _buildInlineSpans(strike, c, st, depth + 1) : [TextSpan(text: strike)],
      ));
    } else if (linkLabel != null) {
      spans.add(TextSpan(
        text: linkLabel,
        style: baseStyle.copyWith(color: c.accent, decoration: TextDecoration.underline),
      ));
    } else if (fileLabel != null) {
      spans.add(TextSpan(
        text: ' $fileLabel ',
        style: TextStyle(
          fontFamily: 'monospace',
          fontSize: (baseStyle.fontSize ?? 15) - 2.0,
          fontWeight: FontWeight.w500,
          backgroundColor: c.accentSoft,
          color: c.accent,
        ),
      ));
    } else if (italic != null) {
      final st = baseStyle.copyWith(fontStyle: FontStyle.italic);
      spans.add(TextSpan(
        style: st,
        children: depth < 2 ? _buildInlineSpans(italic, c, st, depth + 1) : [TextSpan(text: italic)],
      ));
    }
    cursor = m.end;
  }

  if (cursor < text.length) {
    spans.add(TextSpan(text: text.substring(cursor)));
  }
  return spans;
}

class MarkdownContentView extends StatelessWidget {
  const MarkdownContentView({
    super.key,
    required this.markdown,
    this.bodyFontSize = 15.5,
    this.lineHeightFactor = 1.55,
  });

  final String markdown;
  final double bodyFontSize;
  final double lineHeightFactor;

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    final blocks = _parseBlocks(markdown);
    final delta = bodyFontSize - 15.5;
    final bodyStyle = TextStyle(color: c.textPrimary, fontSize: bodyFontSize, height: lineHeightFactor);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        for (var i = 0; i < blocks.length; i++) ...[
          if (i > 0) const SizedBox(height: 10),
          _buildBlock(blocks[i], c, bodyStyle, delta),
        ],
      ],
    );
  }

  Widget _buildBlock(_MdBlock block, AgyPocketColors c, TextStyle bodyStyle, double delta) {
    switch (block) {
      case _MdHeading():
        final size = switch (block.level) {
          1 => 18.5 + delta,
          2 => 17.0 + delta,
          3 => 16.0 + delta,
          _ => 15.0 + delta,
        };
        final st = TextStyle(
          color: block.level <= 3 ? c.textPrimary : c.textSecondary,
          fontSize: size,
          fontWeight: FontWeight.w600,
          height: 1.4,
        );
        return Padding(
          padding: const EdgeInsets.only(top: 4),
          child: Text.rich(TextSpan(style: st, children: _buildInlineSpans(block.text, c, st))),
        );

      case _MdDivider():
        return Padding(
          padding: const EdgeInsets.symmetric(vertical: 4),
          child: Divider(color: c.borderStrong, height: 1, thickness: 0.8),
        );

      case _MdParagraph():
        return Text.rich(TextSpan(style: bodyStyle, children: _buildInlineSpans(block.text, c, bodyStyle)));

      case _MdBulletList():
        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            for (var idx = 0; idx < block.items.length; idx++) ...[
              if (idx > 0) const SizedBox(height: 6),
              Padding(
                padding: EdgeInsets.only(left: block.items[idx].indent * 14.0),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (block.items[idx].checked != null)
                      Container(
                        margin: const EdgeInsets.only(top: 4, right: 9),
                        width: 15,
                        height: 15,
                        decoration: BoxDecoration(
                          color: block.items[idx].checked! ? c.accent : c.surfaceRaised,
                          borderRadius: BorderRadius.circular(4),
                        ),
                        child: block.items[idx].checked!
                            ? Icon(Icons.check_rounded, size: 11, color: c.accentInk)
                            : null,
                      )
                    else
                      Padding(
                        padding: const EdgeInsets.only(right: 9),
                        child: Text(
                          block.items[idx].indent > 0 ? '◦' : '•',
                          style: bodyStyle.copyWith(color: c.textMuted),
                        ),
                      ),
                    Expanded(
                      child: Text.rich(
                        TextSpan(
                          style: bodyStyle,
                          children: _buildInlineSpans(block.items[idx].text, c, bodyStyle),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ],
        );

      case _MdOrderedList():
        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            for (var idx = 0; idx < block.items.length; idx++) ...[
              if (idx > 0) const SizedBox(height: 6),
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: Text(
                      block.items[idx].$1,
                      style: bodyStyle.copyWith(color: c.textMuted, fontSize: bodyFontSize - 1),
                    ),
                  ),
                  Expanded(
                    child: Text.rich(
                      TextSpan(
                        style: bodyStyle,
                        children: _buildInlineSpans(block.items[idx].$2, c, bodyStyle),
                      ),
                    ),
                  ),
                ],
              ),
            ],
          ],
        );

      case _MdQuote():
        final barColor = switch (block.alertType) {
          'WARNING' => c.statusWarn,
          'CAUTION' => c.statusErr,
          _ => c.accent,
        };
        final qStyle = bodyStyle.copyWith(color: c.textSecondary, fontSize: bodyFontSize - 1);
        return Container(
          width: double.infinity,
          decoration: BoxDecoration(
            color: c.surfaceSubtle,
            borderRadius: const BorderRadius.only(
              topRight: Radius.circular(10),
              bottomRight: Radius.circular(10),
            ),
            border: Border(left: BorderSide(color: barColor, width: 3)),
          ),
          padding: const EdgeInsets.fromLTRB(12, 7, 10, 7),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (block.alertType != null) ...[
                Text(
                  block.alertType!,
                  style: TextStyle(color: barColor, fontSize: 11, fontWeight: FontWeight.w700),
                ),
                const SizedBox(height: 3),
              ],
              Text.rich(TextSpan(style: qStyle, children: _buildInlineSpans(block.text, c, qStyle))),
            ],
          ),
        );

      case _MdTable():
        final hdrStyle = TextStyle(
          color: c.textPrimary,
          fontSize: bodyFontSize - 2,
          fontWeight: FontWeight.w600,
        );
        final cellStyle = TextStyle(
          color: c.textSecondary,
          fontSize: bodyFontSize - 2,
          height: 1.4,
        );
        return Container(
          width: double.infinity,
          decoration: BoxDecoration(
            color: c.surface,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: c.borderStrong, width: 0.8),
          ),
          clipBehavior: Clip.antiAlias,
          child: SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Container(
                  color: c.surfaceSubtle,
                  padding: const EdgeInsets.symmetric(vertical: 8, horizontal: 10),
                  child: Row(
                    children: [
                      for (var ci = 0; ci < block.headers.length; ci++)
                        Container(
                          constraints: const BoxConstraints(minWidth: 78, maxWidth: 200),
                          margin: EdgeInsets.only(right: ci < block.headers.length - 1 ? 12 : 0),
                          child: Text.rich(
                            TextSpan(style: hdrStyle, children: _buildInlineSpans(block.headers[ci], c, hdrStyle)),
                          ),
                        ),
                    ],
                  ),
                ),
                for (final row in block.rows) ...[
                  Divider(color: c.border, height: 1, thickness: 0.6),
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 7, horizontal: 10),
                    child: Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        for (var ci = 0; ci < block.headers.length; ci++)
                          Container(
                            constraints: const BoxConstraints(minWidth: 78, maxWidth: 200),
                            margin: EdgeInsets.only(right: ci < block.headers.length - 1 ? 12 : 0),
                            child: Text.rich(
                              TextSpan(
                                style: cellStyle,
                                children: _buildInlineSpans(ci < row.length ? row[ci] : '', c, cellStyle),
                              ),
                            ),
                          ),
                      ],
                    ),
                  ),
                ],
              ],
            ),
          ),
        );

      case _MdCodeBlock():
        return _CodeBlockCard(language: block.language, code: block.code);
    }
  }
}

class _CodeBlockCard extends StatefulWidget {
  const _CodeBlockCard({required this.language, required this.code});
  final String language;
  final String code;

  @override
  State<_CodeBlockCard> createState() => _CodeBlockCardState();
}

class _CodeBlockCardState extends State<_CodeBlockCard> {
  bool _copied = false;

  Future<void> _copy() async {
    await Clipboard.setData(ClipboardData(text: widget.code));
    if (!mounted) return;
    setState(() => _copied = true);
    await Future<void>.delayed(const Duration(milliseconds: 1500));
    if (mounted) setState(() => _copied = false);
  }

  @override
  Widget build(BuildContext context) {
    final c = AgyPocketColors.of(context);
    return Container(
      width: double.infinity,
      decoration: BoxDecoration(
        color: c.codeBg,
        borderRadius: BorderRadius.circular(12),
      ),
      clipBehavior: Clip.antiAlias,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            color: c.codeHeaderBg,
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  widget.language.isEmpty ? 'code' : widget.language,
                  style: const TextStyle(color: Color(0xFF9CA3AF), fontSize: 11.5, fontFamily: 'monospace'),
                ),
                InkWell(
                  onTap: _copy,
                  borderRadius: BorderRadius.circular(6),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(
                          _copied ? Icons.check_rounded : Icons.content_copy_rounded,
                          size: 13,
                          color: _copied ? c.statusOk : const Color(0xFFB4BAC6),
                        ),
                        const SizedBox(width: 4),
                        Text(
                          _copied ? '已复制' : '复制',
                          style: TextStyle(
                            color: _copied ? c.statusOk : const Color(0xFFB4BAC6),
                            fontSize: 11.5,
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
              ],
            ),
          ),
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.all(12),
            child: Text(
              widget.code,
              style: AgyPocketTheme.monoCodeStyle.copyWith(color: c.codeText),
            ),
          ),
        ],
      ),
    );
  }
}
