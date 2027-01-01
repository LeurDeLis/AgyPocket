import { WorkBuddyColors, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

/**
 * Pure ArkTS Markdown & Inline LaTeX Renderer + Dark Copyable Code Block
 * Matches WorkBuddy open-canvas typography across Light (Ceramic) & Dark (Inkstone) themes.
 */

enum MdBlockType {
  HEADING = 0,
  PARAGRAPH = 1,
  BULLET_LIST = 2,
  ORDERED_LIST = 3,
  QUOTE = 4,
  CODE_BLOCK = 5,
  MATH_BLOCK = 6,
  TABLE = 7,
  DIVIDER = 8,
}

enum InlineSpanKind {
  TEXT = 0,
  BOLD = 1,
  ITALIC = 2,
  BOLD_ITALIC = 3,
  STRIKE = 4,
  CODE = 5,
  LINK = 6,
  FILE_BADGE = 7,
  MATH = 8,
}

class MdBulletItem {
  id: string = '';
  text: string = '';
  indentLevel: number = 0;
  hasCheckbox: boolean = false;
  checked: boolean = false;

  constructor(
    id: string,
    text: string,
    indentLevel: number = 0,
    hasCheckbox: boolean = false,
    checked: boolean = false,
  ) {
    this.id = id;
    this.text = text;
    this.indentLevel = indentLevel;
    this.hasCheckbox = hasCheckbox;
    this.checked = checked;
  }
}

class MdOrderedItem {
  id: string = '';
  numLabel: string = '';
  text: string = '';

  constructor(id: string, numLabel: string, text: string) {
    this.id = id;
    this.numLabel = numLabel;
    this.text = text;
  }
}

class MdTableRow {
  id: string = '';
  cells: string[] = [];

  constructor(id: string, cells: string[]) {
    this.id = id;
    this.cells = cells;
  }
}

class MdBlock {
  id: string = '';
  type: MdBlockType = MdBlockType.PARAGRAPH;
  level: number = 1;
  text: string = '';
  language: string = '';
  alertType: string = '';
  bullets: MdBulletItem[] = [];
  ordered: MdOrderedItem[] = [];
  headers: string[] = [];
  rows: MdTableRow[] = [];

  constructor(id: string, type: MdBlockType) {
    this.id = id;
    this.type = type;
  }
}

class InlineSpan {
  id: string = '';
  kind: InlineSpanKind = InlineSpanKind.TEXT;
  text: string = '';

  constructor(id: string, kind: InlineSpanKind, text: string) {
    this.id = id;
    this.kind = kind;
    this.text = text;
  }
}

const BULLET_REGEX: RegExp = /^(\s*)[-*+]\s+(.+)$/;
const TASK_PREFIX_REGEX: RegExp = /^\[( |x|X)\]\s+(.+)$/;
const ORDERED_REGEX: RegExp = /^\s*(\d+\.)\s+(.+)$/;
const HEADING_REGEX: RegExp = /^(#{1,6})\s+(.+)$/;
const QUOTE_REGEX: RegExp = /^>\s?(.*)$/;
const ALERT_TAG_REGEX: RegExp = /^\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]$/i;
const HR_REGEX: RegExp = /^([-*_])\1{2,}\s*$/;
const FENCE_REGEX: RegExp = /^(`{3,})(.*)$/;
const TABLE_SEP_REGEX: RegExp = /^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)+\|?\s*$/;

function isMathBlockStart(trimmed: string): boolean {
  return trimmed.startsWith('$$') || trimmed.startsWith('\\[');
}

function splitMarkdownTableRow(line: string): string[] {
  let clean = line.trim();
  if (clean.startsWith('|')) {
    clean = clean.slice(1);
  }
  if (clean.endsWith('|')) {
    clean = clean.slice(0, clean.length - 1);
  }
  const rawCells = clean.split('|');
  const out: string[] = [];
  for (let i = 0; i < rawCells.length; i++) {
    out.push(rawCells[i].trim());
  }
  return out;
}

function prettifyLatex(raw: string): string {
  let out = raw.trim();
  // Fractions \frac{a}{b} -> (a / b)
  out = out.replace(/\\frac\{([^{}]+)\}\{([^{}]+)\}/g, '($1 / $2)');
  out = out.replace(/\\sqrt\{([^{}]+)\}/g, '√($1)');
  out = out.replace(/\\text\{([^{}]+)\}/g, '$1');
  out = out.replace(/\\mathrm\{([^{}]+)\}/g, '$1');
  out = out.replace(/\\mathbf\{([^{}]+)\}/g, '$1');
  out = out.replace(/\\times/g, '×');
  out = out.replace(/\\cdot/g, '·');
  out = out.replace(/\\pm/g, '±');
  out = out.replace(/\\approx/g, '≈');
  out = out.replace(/\\neq|\\ne/g, '≠');
  out = out.replace(/\\leq|\\le/g, '≤');
  out = out.replace(/\\geq|\\ge/g, '≥');
  out = out.replace(/\\rightarrow|\\to/g, '→');
  out = out.replace(/\\leftarrow/g, '←');
  out = out.replace(/\\infty/g, '∞');
  out = out.replace(/\\sum/g, '∑');
  out = out.replace(/\\prod/g, '∏');
  out = out.replace(/\\alpha/g, 'α');
  out = out.replace(/\\beta/g, 'β');
  out = out.replace(/\\gamma/g, 'γ');
  out = out.replace(/\\delta/g, 'δ');
  out = out.replace(/\\Delta/g, 'Δ');
  out = out.replace(/\\theta/g, 'θ');
  out = out.replace(/\\lambda/g, 'λ');
  out = out.replace(/\\mu/g, 'μ');
  out = out.replace(/\\pi/g, 'π');
  out = out.replace(/\\sigma/g, 'σ');
  out = out.replace(/\\omega/g, 'ω');
  out = out.replace(/\\Omega/g, 'Ω');
  out = out.replace(/\\%/g, '%');
  out = out.replace(/\\,/g, ' ');
  out = out.replace(/\\;/g, ' ');
  out = out.replace(/\\left|\\right/g, '');
  return out;
}

function isLikelyInlineMath(candidate: string): boolean {
  const trimmed = candidate.trim();
  if (trimmed.length === 0) {
    return false;
  }
  if (/^\d+(?:[.,]\d+)?$/.test(trimmed)) {
    return false;
  }
  if (trimmed.startsWith(' ') || trimmed.endsWith(' ')) {
    return false;
  }
  if (/[\\^_=+\-*/<>]/.test(trimmed)) {
    return true;
  }
  if (/^[a-zA-Z][a-zA-Z0-9_()]*$/.test(trimmed) && trimmed.length <= 16) {
    return true;
  }
  return false;
}

function parseMarkdownBlocks(source: string): MdBlock[] {
  const normalized = source.replace(/\r\n/g, '\n');
  const lines = normalized.split('\n');
  const blocks: MdBlock[] = [];
  let i = 0;
  let seq = 0;

  while (i < lines.length) {
    const line = lines[i];
    const trimmed = line.trim();

    if (trimmed.length === 0) {
      i += 1;
      continue;
    }

    // Fenced code block
    const fenceMatch = FENCE_REGEX.exec(trimmed);
    if (fenceMatch !== null) {
      const fence = fenceMatch[1];
      const lang = fenceMatch[2].trim();
      const codeLines: string[] = [];
      i += 1;
      while (i < lines.length && !lines[i].trim().startsWith(fence)) {
        codeLines.push(lines[i]);
        i += 1;
      }
      if (i < lines.length) {
        i += 1;
      }
      const blk = new MdBlock(`b_${seq++}`, MdBlockType.CODE_BLOCK);
      blk.language = lang;
      blk.text = codeLines.join('\n');
      blocks.push(blk);
      continue;
    }

    // Display math block $$...$$
    if (trimmed.startsWith('$$')) {
      const afterOpen = trimmed.slice(2);
      const closeSame = afterOpen.indexOf('$$');
      if (closeSame >= 0) {
        const latex = afterOpen.slice(0, closeSame).trim();
        const trailing = afterOpen.slice(closeSame + 2).trim();
        if (latex.length > 0) {
          const mb = new MdBlock(`b_${seq++}`, MdBlockType.MATH_BLOCK);
          mb.text = latex;
          blocks.push(mb);
        }
        if (trailing.length > 0) {
          const pb = new MdBlock(`b_${seq++}`, MdBlockType.PARAGRAPH);
          pb.text = trailing;
          blocks.push(pb);
        }
        i += 1;
        continue;
      }
      const mathLines: string[] = [];
      if (afterOpen.trim().length > 0) {
        mathLines.push(afterOpen.trim());
      }
      i += 1;
      while (i < lines.length) {
        const cur = lines[i].trim();
        const endIdx = cur.indexOf('$$');
        if (endIdx >= 0) {
          const before = cur.slice(0, endIdx).trim();
          if (before.length > 0) {
            mathLines.push(before);
          }
          i += 1;
          break;
        }
        mathLines.push(lines[i]);
        i += 1;
      }
      const joined = mathLines.join('\n').trim();
      if (joined.length > 0) {
        const mb = new MdBlock(`b_${seq++}`, MdBlockType.MATH_BLOCK);
        mb.text = joined;
        blocks.push(mb);
      }
      continue;
    }

    // Display math block \[...\]
    if (trimmed.startsWith('\\[')) {
      const afterOpen = trimmed.slice(2);
      const closeSame = afterOpen.indexOf('\\]');
      if (closeSame >= 0) {
        const latex = afterOpen.slice(0, closeSame).trim();
        const trailing = afterOpen.slice(closeSame + 2).trim();
        if (latex.length > 0) {
          const mb = new MdBlock(`b_${seq++}`, MdBlockType.MATH_BLOCK);
          mb.text = latex;
          blocks.push(mb);
        }
        if (trailing.length > 0) {
          const pb = new MdBlock(`b_${seq++}`, MdBlockType.PARAGRAPH);
          pb.text = trailing;
          blocks.push(pb);
        }
        i += 1;
        continue;
      }
      const mathLines: string[] = [];
      if (afterOpen.trim().length > 0) {
        mathLines.push(afterOpen.trim());
      }
      i += 1;
      while (i < lines.length) {
        const cur = lines[i].trim();
        const endIdx = cur.indexOf('\\]');
        if (endIdx >= 0) {
          const before = cur.slice(0, endIdx).trim();
          if (before.length > 0) {
            mathLines.push(before);
          }
          i += 1;
          break;
        }
        mathLines.push(lines[i]);
        i += 1;
      }
      const joined = mathLines.join('\n').trim();
      if (joined.length > 0) {
        const mb = new MdBlock(`b_${seq++}`, MdBlockType.MATH_BLOCK);
        mb.text = joined;
        blocks.push(mb);
      }
      continue;
    }

    // Horizontal rule
    if (HR_REGEX.test(trimmed)) {
      blocks.push(new MdBlock(`b_${seq++}`, MdBlockType.DIVIDER));
      i += 1;
      continue;
    }

    // Heading
    const headingMatch = HEADING_REGEX.exec(trimmed);
    if (headingMatch !== null) {
      const hb = new MdBlock(`b_${seq++}`, MdBlockType.HEADING);
      hb.level = headingMatch[1].length;
      hb.text = headingMatch[2].trim();
      blocks.push(hb);
      i += 1;
      continue;
    }

    // Table
    if (trimmed.indexOf('|') >= 0 && i + 1 < lines.length && TABLE_SEP_REGEX.test(lines[i + 1])) {
      const tb = new MdBlock(`b_${seq++}`, MdBlockType.TABLE);
      tb.headers = splitMarkdownTableRow(line);
      i += 2;
      let rSeq = 0;
      while (i < lines.length && lines[i].trim().length > 0 && lines[i].indexOf('|') >= 0) {
        tb.rows.push(new MdTableRow(`tr_${seq}_${rSeq++}`, splitMarkdownTableRow(lines[i])));
        i += 1;
      }
      blocks.push(tb);
      continue;
    }

    // Blockquote / GitHub Alert
    if (QUOTE_REGEX.test(trimmed)) {
      const qLines: string[] = [];
      while (i < lines.length) {
        const qm = QUOTE_REGEX.exec(lines[i].trim());
        if (qm === null) {
          break;
        }
        qLines.push(qm[1]);
        i += 1;
      }
      let alertType = '';
      if (qLines.length > 0) {
        const am = ALERT_TAG_REGEX.exec(qLines[0].trim());
        if (am !== null) {
          alertType = am[1].toUpperCase();
          qLines.shift();
        }
      }
      const qb = new MdBlock(`b_${seq++}`, MdBlockType.QUOTE);
      qb.alertType = alertType;
      qb.text = qLines.join('\n');
      blocks.push(qb);
      continue;
    }

    // Bullet list
    if (BULLET_REGEX.test(line)) {
      const bl = new MdBlock(`b_${seq++}`, MdBlockType.BULLET_LIST);
      let biSeq = 0;
      while (i < lines.length) {
        const bm = BULLET_REGEX.exec(lines[i]);
        if (bm === null) {
          break;
        }
        const indent = Math.max(0, Math.min(3, Math.floor(bm[1].length / 2)));
        const rawBody = bm[2].trim();
        const tm = TASK_PREFIX_REGEX.exec(rawBody);
        if (tm !== null) {
          bl.bullets.push(
            new MdBulletItem(
              `li_${seq}_${biSeq++}`,
              tm[2].trim(),
              indent,
              true,
              tm[1].toLowerCase() === 'x',
            ),
          );
        } else {
          bl.bullets.push(new MdBulletItem(`li_${seq}_${biSeq++}`, rawBody, indent, false, false));
        }
        i += 1;
      }
      blocks.push(bl);
      continue;
    }

    // Ordered list
    if (ORDERED_REGEX.test(line)) {
      const ol = new MdBlock(`b_${seq++}`, MdBlockType.ORDERED_LIST);
      let oiSeq = 0;
      while (i < lines.length) {
        const om = ORDERED_REGEX.exec(lines[i]);
        if (om === null) {
          break;
        }
        ol.ordered.push(new MdOrderedItem(`ol_${seq}_${oiSeq++}`, om[1], om[2].trim()));
        i += 1;
      }
      blocks.push(ol);
      continue;
    }

    // Paragraph
    const paraLines: string[] = [];
    while (i < lines.length) {
      const curLine = lines[i];
      const curTrim = curLine.trim();
      if (
        curTrim.length === 0 ||
        FENCE_REGEX.test(curTrim) ||
        isMathBlockStart(curTrim) ||
        HR_REGEX.test(curTrim) ||
        HEADING_REGEX.test(curTrim) ||
        QUOTE_REGEX.test(curTrim) ||
        BULLET_REGEX.test(curLine) ||
        ORDERED_REGEX.test(curLine) ||
        (curTrim.indexOf('|') >= 0 && i + 1 < lines.length && TABLE_SEP_REGEX.test(lines[i + 1]))
      ) {
        break;
      }
      paraLines.push(curLine);
      i += 1;
    }
    if (paraLines.length > 0) {
      const pb = new MdBlock(`b_${seq++}`, MdBlockType.PARAGRAPH);
      pb.text = paraLines.join('\n');
      blocks.push(pb);
    } else {
      i += 1;
    }
  }

  return blocks;
}

const INLINE_TOKEN_PATTERN: string =
  '`([^`\\n]+)`|\\\\\\$|\\$\\$([^\\n]+?)\\$\\$|\\\\\\((.+?)\\\\\\)|\\$([^$\\n]+?)\\$|\\*\\*\\*([^*\\n]+)\\*\\*\\*|\\*\\*([^*]+)\\*\\*|~~([^~\\n]+)~~|\\[([^\\]]+)\\]\\((https?:\\/\\/[^\\s)]+)\\)|\\[([^\\]]+)\\]\\(((?:file|conversation):\\/\\/[^\\s)]+)\\)|\\*([^*\\n]+)\\*';

function parseInlineSpans(text: string): InlineSpan[] {
  const spans: InlineSpan[] = [];
  const regex = new RegExp(INLINE_TOKEN_PATTERN, 'g');
  let cursor = 0;
  let seq = 0;

  while (cursor < text.length) {
    regex.lastIndex = cursor;
    const match = regex.exec(text);
    if (match === null) {
      break;
    }
    const startIdx = match.index;
    if (startIdx > cursor) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.TEXT, text.slice(cursor, startIdx)));
    }
    const full = match[0];
    const inlineCode = match[1];
    const dblMath = match[2];
    const parenMath = match[3];
    const dollarMath = match[4];
    const boldItalic = match[5];
    const bold = match[6];
    const strike = match[7];
    const linkLabel = match[8];
    const fileLabel = match[10];
    const italic = match[12];

    if (inlineCode !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.CODE, ` ${inlineCode} `));
      cursor = startIdx + full.length;
    } else if (full === '\\$') {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.TEXT, '$'));
      cursor = startIdx + full.length;
    } else if (dblMath !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.MATH, ` ${prettifyLatex(dblMath)} `));
      cursor = startIdx + full.length;
    } else if (parenMath !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.MATH, ` ${prettifyLatex(parenMath)} `));
      cursor = startIdx + full.length;
    } else if (dollarMath !== undefined) {
      const prevChar = startIdx > 0 ? text.charAt(startIdx - 1) : '';
      if (prevChar !== '\\' && isLikelyInlineMath(dollarMath)) {
        spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.MATH, ` ${prettifyLatex(dollarMath)} `));
        cursor = startIdx + full.length;
      } else {
        spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.TEXT, '$'));
        cursor = startIdx + 1;
      }
    } else if (boldItalic !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.BOLD_ITALIC, boldItalic));
      cursor = startIdx + full.length;
    } else if (bold !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.BOLD, bold));
      cursor = startIdx + full.length;
    } else if (strike !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.STRIKE, strike));
      cursor = startIdx + full.length;
    } else if (linkLabel !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.LINK, linkLabel));
      cursor = startIdx + full.length;
    } else if (fileLabel !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.FILE_BADGE, ` ${fileLabel} `));
      cursor = startIdx + full.length;
    } else if (italic !== undefined) {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.ITALIC, italic));
      cursor = startIdx + full.length;
    } else {
      spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.TEXT, full));
      cursor = startIdx + full.length;
    }
  }

  if (cursor < text.length) {
    spans.push(new InlineSpan(`s_${seq++}`, InlineSpanKind.TEXT, text.slice(cursor)));
  }
  if (spans.length === 0) {
    spans.push(new InlineSpan('s_empty', InlineSpanKind.TEXT, text));
  }
  return spans;
}

/**
 * Crisp WorkBuddy linear copy icon rendered natively without relying on unverified symbol names.
 */
@Component
export struct WorkBuddyCopyGlyph {
  @Prop glyphSize: number = 13;
  @Prop glyphColor: string = '#7A7A7A';

  build() {
    Stack({ alignContent: Alignment.TopStart }) {
      // Back sheet outline
      Column()
        .width(this.glyphSize * 0.66)
        .height(this.glyphSize * 0.72)
        .borderRadius(2.2)
        .border({ width: 1.35, color: this.glyphColor })
        .offset({ x: this.glyphSize * 0.28, y: 0 })

      // Front sheet outline
      Column()
        .width(this.glyphSize * 0.66)
        .height(this.glyphSize * 0.72)
        .borderRadius(2.2)
        .border({ width: 1.35, color: this.glyphColor })
        .offset({ x: 0, y: this.glyphSize * 0.24 })
    }
    .width(this.glyphSize)
    .height(this.glyphSize)
  }
}

@Component
struct InlineMarkdownText {
  @ObjectLink colors: WorkBuddyColors;
  @Prop sourceText: string = '';
  @Prop textColor: string = '';
  @Prop fontSizeFp: number = 15.5;
  @Prop lineHeightFp: number = 25;
  @Prop baseFontWeight: number = 400;

  private resolveBaseColor(): string {
    return this.textColor.length > 0 ? this.textColor : this.colors.inkPrimary;
  }

  build() {
    Text() {
      ForEach(
        parseInlineSpans(this.sourceText),
        (sp: InlineSpan) => {
          if (sp.kind === InlineSpanKind.CODE) {
            Span(sp.text)
              .fontFamily('monospace')
              .fontSize(Math.max(12, this.fontSizeFp - 2))
              .fontColor(this.colors.inkPrimary)
              .textBackgroundStyle({ color: this.colors.muted, radius: 4 })
          } else if (sp.kind === InlineSpanKind.MATH) {
            Span(sp.text)
              .fontFamily('monospace')
              .fontSize(Math.max(12.5, this.fontSizeFp - 1.2))
              .fontWeight(500)
              .fontColor(this.colors.inkPrimary)
              .textBackgroundStyle({ color: this.colors.muted, radius: 4 })
          } else if (sp.kind === InlineSpanKind.FILE_BADGE) {
            Span(sp.text)
              .fontFamily('monospace')
              .fontSize(Math.max(12, this.fontSizeFp - 2))
              .fontWeight(500)
              .fontColor(this.colors.emerald)
              .textBackgroundStyle({ color: this.colors.emeraldSoft, radius: 4 })
          } else if (sp.kind === InlineSpanKind.BOLD_ITALIC) {
            Span(sp.text)
              .fontWeight(600)
              .fontStyle(FontStyle.Italic)
              .fontColor(this.colors.inkPrimary)
          } else if (sp.kind === InlineSpanKind.BOLD) {
            Span(sp.text)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
          } else if (sp.kind === InlineSpanKind.ITALIC) {
            Span(sp.text)
              .fontStyle(FontStyle.Italic)
              .fontColor(this.resolveBaseColor())
          } else if (sp.kind === InlineSpanKind.STRIKE) {
            Span(sp.text)
              .fontColor(this.colors.inkTertiary)
              .decoration({ type: TextDecorationType.LineThrough, color: this.colors.inkTertiary })
          } else if (sp.kind === InlineSpanKind.LINK) {
            Span(sp.text)
              .fontColor(this.colors.linkBlue)
              .decoration({ type: TextDecorationType.Underline, color: this.colors.linkBlue })
          } else {
            Span(sp.text)
              .fontColor(this.resolveBaseColor())
          }
        },
        (sp: InlineSpan) => sp.id,
      )
    }
    .fontSize(this.fontSizeFp)
    .fontWeight(this.baseFontWeight)
    .lineHeight(this.lineHeightFp)
    .copyOption(CopyOptions.LocalDevice)
  }
}

@Component
struct MarkdownCodeBlockCard {
  @ObjectLink colors: WorkBuddyColors;
  @Prop language: string = '';
  @Prop code: string = '';
  onCopyCode: (code: string) => void = () => {};

  @State private copied: boolean = false;
  private copiedTimerId: number = -1;

  aboutToDisappear(): void {
    if (this.copiedTimerId >= 0) {
      clearTimeout(this.copiedTimerId);
      this.copiedTimerId = -1;
    }
  }

  private handleCopy(): void {
    this.onCopyCode(this.code);
    this.copied = true;
    if (this.copiedTimerId >= 0) {
      clearTimeout(this.copiedTimerId);
    }
    this.copiedTimerId = setTimeout(() => {
      this.copiedTimerId = -1;
      this.copied = false;
    }, 1500);
  }

  build() {
    Column() {
      // Dark ceramic code header
      Row({ space: 8 }) {
        Text(this.language.trim().length > 0 ? this.language.trim() : 'code')
          .fontFamily('monospace')
          .fontSize(11.5)
          .fontColor('#A0A8B8')
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        Row({ space: 4 }) {
          if (this.copied) {
            SymbolGlyph($r('sys.symbol.checkmark'))
              .fontSize(12)
              .fontColor([this.colors.emeraldBright])
              .fontWeight(FontWeight.Bold)
          } else {
            WorkBuddyCopyGlyph({
              glyphSize: 12,
              glyphColor: '#E2E6EE',
            })
          }
          Text(this.copied ? '已复制' : '复制')
            .fontSize(11)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.copied ? this.colors.emeraldBright : '#E2E6EE')
            .maxLines(1)
        }
        .padding({ left: 9, right: 9, top: 4, bottom: 4 })
        .borderRadius(8)
        .backgroundColor('rgba(255, 255, 255, 0.08)')
        .onClick(() => {
          this.handleCopy();
        })
      }
      .width('100%')
      .padding({ left: 13, right: 11, top: 8, bottom: 8 })
      .backgroundColor(this.colors.codeHeaderBg)
      .alignItems(VerticalAlign.Center)

      // Horizontally scrollable code body
      Scroll() {
        Text(this.code)
          .fontFamily('monospace')
          .fontSize(12.5)
          .lineHeight(19.5)
          .fontColor(this.colors.codeText)
          .copyOption(CopyOptions.LocalDevice)
          .padding(13)
      }
      .width('100%')
      .scrollable(ScrollDirection.Horizontal)
      .scrollBar(BarState.Off)
    }
    .width('100%')
    .borderRadius(WorkBuddyRadii.CODE_BLOCK)
    .backgroundColor(this.colors.codeBg)
    .border({ width: 1, color: 'rgba(255, 255, 255, 0.08)' })
    .clip(true)
  }
}

/**
 * Open-Canvas Markdown block renderer for ChatView assistant responses.
 */
@Component
export struct MarkdownBlockView {
  @ObjectLink colors: WorkBuddyColors;
  @Prop markdown: string = '';
  @Prop bodyFontSizeFp: number = 15.5;
  @Prop lineHeightFp: number = 25;
  onCopyCode: (code: string) => void = () => {};

  private getHeadingSize(level: number): number {
    const delta = this.bodyFontSizeFp - 15.5;
    if (level === 1) {
      return 18.5 + delta;
    }
    if (level === 2) {
      return 17 + delta;
    }
    if (level === 3) {
      return 16 + delta;
    }
    return 15 + delta;
  }

  private getAlertBarColor(alertType: string): string {
    if (alertType === 'WARNING') {
      return this.colors.warnAmber;
    }
    if (alertType === 'CAUTION') {
      return this.colors.dangerRed;
    }
    return this.colors.emerald;
  }

  build() {
    Column({ space: 10 }) {
      ForEach(
        parseMarkdownBlocks(this.markdown),
        (block: MdBlock) => {
          if (block.type === MdBlockType.HEADING) {
            InlineMarkdownText({
              colors: this.colors,
              sourceText: block.text,
              textColor: block.level <= 3 ? this.colors.inkPrimary : this.colors.inkSecondary,
              fontSizeFp: this.getHeadingSize(block.level),
              lineHeightFp: 24 + (this.bodyFontSizeFp - 15.5),
              baseFontWeight: 600,
            })
              .width('100%')
              .padding({ top: 3 })
          } else if (block.type === MdBlockType.DIVIDER) {
            Column()
              .width('100%')
              .height(0.8)
              .backgroundColor(this.colors.hairline)
              .margin({ top: 4, bottom: 4 })
          } else if (block.type === MdBlockType.PARAGRAPH) {
            InlineMarkdownText({
              colors: this.colors,
              sourceText: block.text,
              textColor: this.colors.inkPrimary,
              fontSizeFp: this.bodyFontSizeFp,
              lineHeightFp: this.lineHeightFp,
              baseFontWeight: 400,
            })
              .width('100%')
          } else if (block.type === MdBlockType.CODE_BLOCK) {
            MarkdownCodeBlockCard({
              colors: this.colors,
              language: block.language,
              code: block.text,
              onCopyCode: this.onCopyCode,
            })
          } else if (block.type === MdBlockType.MATH_BLOCK) {
            Column({ space: 6 }) {
              Row() {
                Text('FORMULA')
                  .fontSize(9.5)
                  .fontWeight(600)
                  .fontColor(this.colors.inkTertiary)
                  .letterSpacing(0.8)
                Blank()
              }
              .width('100%')

              Scroll() {
                Text(prettifyLatex(block.text))
                  .fontFamily('monospace')
                  .fontSize(Math.max(13, this.bodyFontSizeFp - 1))
                  .lineHeight(22)
                  .fontColor(this.colors.inkPrimary)
                  .copyOption(CopyOptions.LocalDevice)
              }
              .width('100%')
              .scrollable(ScrollDirection.Horizontal)
              .scrollBar(BarState.Off)
            }
            .width('100%')
            .padding({ left: 13, right: 13, top: 10, bottom: 11 })
            .borderRadius(14)
            .backgroundColor(this.colors.muted)
            .border({ width: 1, color: this.colors.subtleBorder })
          } else if (block.type === MdBlockType.QUOTE) {
            Column({ space: 3 }) {
              if (block.alertType.length > 0) {
                Text(block.alertType)
                  .fontSize(11)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getAlertBarColor(block.alertType))
              }
              InlineMarkdownText({
                colors: this.colors,
                sourceText: block.text,
                textColor: this.colors.inkSecondary,
                fontSizeFp: Math.max(12.5, this.bodyFontSizeFp - 1),
                lineHeightFp: Math.max(19, this.lineHeightFp - 2),
                baseFontWeight: 400,
              })
                .width('100%')
            }
            .width('100%')
            .padding({ left: 12, right: 12, top: 8, bottom: 8 })
            .alignItems(HorizontalAlign.Start)
            .borderRadius({
              topLeft: 4,
              bottomLeft: 4,
              topRight: 12,
              bottomRight: 12,
            })
            .backgroundColor(this.colors.muted)
            .border({
              width: { left: 3, top: 0, right: 0, bottom: 0 },
              color: this.getAlertBarColor(block.alertType),
            })
            .clip(true)
          } else if (block.type === MdBlockType.BULLET_LIST) {
            Column({ space: 6 }) {
              ForEach(
                block.bullets,
                (item: MdBulletItem) => {
                  Row({ space: 9 }) {
                    if (item.hasCheckbox) {
                      Stack({ alignContent: Alignment.Center }) {
                        if (item.checked) {
                          SymbolGlyph($r('sys.symbol.checkmark'))
                            .fontSize(10)
                            .fontColor([this.colors.inkInverse])
                            .fontWeight(FontWeight.Bold)
                        }
                      }
                      .width(15)
                      .height(15)
                      .margin({ top: 4.5 })
                      .borderRadius(4)
                      .backgroundColor(item.checked ? this.colors.emerald : this.colors.muted)
                      .border(
                        item.checked
                          ? { width: 0, color: Color.Transparent }
                          : { width: 1, color: this.colors.subtleBorder },
                      )
                    } else {
                      Text(item.indentLevel > 0 ? '◦' : '•')
                        .fontSize(this.bodyFontSizeFp)
                        .lineHeight(this.lineHeightFp)
                        .fontColor(this.colors.inkTertiary)
                    }

                    InlineMarkdownText({
                      colors: this.colors,
                      sourceText: item.text,
                      textColor: this.colors.inkPrimary,
                      fontSizeFp: this.bodyFontSizeFp,
                      lineHeightFp: this.lineHeightFp,
                      baseFontWeight: 400,
                    })
                      .layoutWeight(1)
                  }
                  .width('100%')
                  .padding({ left: item.indentLevel * 14 })
                  .alignItems(VerticalAlign.Top)
                },
                (item: MdBulletItem) => item.id,
              )
            }
            .width('100%')
          } else if (block.type === MdBlockType.ORDERED_LIST) {
            Column({ space: 6 }) {
              ForEach(
                block.ordered,
                (item: MdOrderedItem) => {
                  Row({ space: 8 }) {
                    Text(item.numLabel)
                      .fontSize(Math.max(12.5, this.bodyFontSizeFp - 1))
                      .lineHeight(this.lineHeightFp)
                      .fontColor(this.colors.inkTertiary)
                    InlineMarkdownText({
                      colors: this.colors,
                      sourceText: item.text,
                      textColor: this.colors.inkPrimary,
                      fontSizeFp: this.bodyFontSizeFp,
                      lineHeightFp: this.lineHeightFp,
                      baseFontWeight: 400,
                    })
                      .layoutWeight(1)
                  }
                  .width('100%')
                  .alignItems(VerticalAlign.Top)
                },
                (item: MdOrderedItem) => item.id,
              )
            }
            .width('100%')
          } else if (block.type === MdBlockType.TABLE) {
            Column() {
              Scroll() {
                Column() {
                  // Table header
                  Row({ space: 12 }) {
                    ForEach(
                      block.headers,
                      (header: string, hIdx: number) => {
                        InlineMarkdownText({
                          colors: this.colors,
                          sourceText: header,
                          textColor: this.colors.inkPrimary,
                          fontSizeFp: Math.max(12, this.bodyFontSizeFp - 2),
                          lineHeightFp: Math.max(18, this.lineHeightFp - 4),
                          baseFontWeight: 600,
                        })
                          .constraintSize({ minWidth: 78, maxWidth: 200 })
                      },
                      (_h: string, hIdx: number) => `th_${block.id}_${hIdx}`,
                    )
                  }
                  .padding({ left: 11, right: 11, top: 8, bottom: 8 })
                  .backgroundColor(this.colors.muted)

                  // Table rows
                  ForEach(
                    block.rows,
                    (row: MdTableRow) => {
                      Column() {
                        Column()
                          .width('100%')
                          .height(0.7)
                          .backgroundColor(this.colors.hairline)

                        Row({ space: 12 }) {
                          ForEach(
                            block.headers,
                            (_h: string, colIdx: number) => {
                              InlineMarkdownText({
                                colors: this.colors,
                                sourceText: colIdx < row.cells.length ? row.cells[colIdx] : '',
                                textColor: this.colors.inkSecondary,
                                fontSizeFp: Math.max(12, this.bodyFontSizeFp - 2),
                                lineHeightFp: Math.max(18, this.lineHeightFp - 4),
                                baseFontWeight: 400,
                              })
                                .constraintSize({ minWidth: 78, maxWidth: 200 })
                            },
                            (_h: string, colIdx: number) => `td_${row.id}_${colIdx}`,
                          )
                        }
                        .padding({ left: 11, right: 11, top: 7.5, bottom: 7.5 })
                      }
                    },
                    (row: MdTableRow) => row.id,
                  )
                }
                .alignItems(HorizontalAlign.Start)
              }
              .width('100%')
              .scrollable(ScrollDirection.Horizontal)
              .scrollBar(BarState.Off)
            }
            .width('100%')
            .borderRadius(14)
            .backgroundColor(this.colors.surface)
            .border({ width: 1, color: this.colors.subtleBorder })
            .clip(true)
          }
        },
        (block: MdBlock) => block.id,
      )
    }
    .width('100%')
    .alignItems(HorizontalAlign.Start)
  }
}
