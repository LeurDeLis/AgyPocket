package com.example.agypocket.ui.components

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.ui.theme.AgyPocketColors
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import com.example.agypocket.ui.theme.LocalWorkBuddyPalette
import com.example.agypocket.ui.theme.MonoCodeStyle
import com.example.agypocket.ui.theme.TabularNumStyle
import com.example.agypocket.ui.theme.WorkBuddyRadii
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class BulletItem(
    val text: String,
    val indentLevel: Int = 0,
    val checked: Boolean? = null,
)

sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
    data class BulletList(val items: List<BulletItem>) : MarkdownBlock()
    data class OrderedList(val items: List<Pair<String, String>>) : MarkdownBlock()
    data class Quote(val text: String, val alertType: String? = null) : MarkdownBlock()
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock()
    data class MathBlock(val latex: String) : MarkdownBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock()
    data object Divider : MarkdownBlock()
}

private val BULLET_REGEX = Regex("^(\\s*)[-*+]\\s+(.+)$")
private val TASK_PREFIX_REGEX = Regex("^\\[( |x|X)]\\s+(.+)$")
private val ORDERED_REGEX = Regex("^\\s*(\\d+\\.)\\s+(.+)$")
private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.+)$")
private val QUOTE_REGEX = Regex("^>\\s?(.*)$")
private val ALERT_TAG_REGEX = Regex("^\\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)]$", RegexOption.IGNORE_CASE)
private val HR_REGEX = Regex("^([-*_])\\1{2,}\\s*$")
private val FENCE_REGEX = Regex("^(`{3,})(.*)$")
private val TABLE_SEP_REGEX = Regex("^\\s*\\|?\\s*:?-{2,}:?\\s*(\\|\\s*:?-{2,}:?\\s*)+\\|?\\s*$")

private fun isMathBlockStart(trimmed: String): Boolean =
    trimmed.startsWith("$$") || trimmed.startsWith("\\[")

private fun splitMarkdownTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

fun parseMarkdownBlocks(source: String): List<MarkdownBlock> {
    val lines = source.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        val fenceMatch = FENCE_REGEX.matchEntire(trimmed)
        if (fenceMatch != null) {
            val fence = fenceMatch.groupValues[1]
            val lang = fenceMatch.groupValues[2].trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) i++
            blocks.add(MarkdownBlock.CodeBlock(language = lang, code = codeLines.joinToString("\n")))
            continue
        }

        // Display LaTeX math block: `$$...$$` (single-line or multi-line) and `\[...\]`
        if (trimmed.startsWith("$$")) {
            val afterOpen = trimmed.removePrefix("$$")
            val closeInSame = afterOpen.indexOf("$$")
            if (closeInSame >= 0) {
                val latex = afterOpen.substring(0, closeInSame).trim()
                val trailing = afterOpen.substring(closeInSame + 2).trim()
                if (latex.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(latex))
                if (trailing.isNotEmpty()) blocks.add(MarkdownBlock.Paragraph(trailing))
                i++
                continue
            }
            val mathLines = mutableListOf<String>()
            if (afterOpen.trim().isNotEmpty()) mathLines.add(afterOpen.trim())
            i++
            while (i < lines.size) {
                val cur = lines[i].trim()
                val endIdx = cur.indexOf("$$")
                if (endIdx >= 0) {
                    val before = cur.substring(0, endIdx).trim()
                    if (before.isNotEmpty()) mathLines.add(before)
                    i++
                    break
                }
                mathLines.add(lines[i])
                i++
            }
            val latex = mathLines.joinToString("\n").trim()
            if (latex.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(latex))
            continue
        }

        if (trimmed.startsWith("\\[")) {
            val afterOpen = trimmed.removePrefix("\\[")
            val closeInSame = afterOpen.indexOf("\\]")
            if (closeInSame >= 0) {
                val latex = afterOpen.substring(0, closeInSame).trim()
                val trailing = afterOpen.substring(closeInSame + 2).trim()
                if (latex.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(latex))
                if (trailing.isNotEmpty()) blocks.add(MarkdownBlock.Paragraph(trailing))
                i++
                continue
            }
            val mathLines = mutableListOf<String>()
            if (afterOpen.trim().isNotEmpty()) mathLines.add(afterOpen.trim())
            i++
            while (i < lines.size) {
                val cur = lines[i].trim()
                val endIdx = cur.indexOf("\\]")
                if (endIdx >= 0) {
                    val before = cur.substring(0, endIdx).trim()
                    if (before.isNotEmpty()) mathLines.add(before)
                    i++
                    break
                }
                mathLines.add(lines[i])
                i++
            }
            val latex = mathLines.joinToString("\n").trim()
            if (latex.isNotEmpty()) blocks.add(MarkdownBlock.MathBlock(latex))
            continue
        }

        if (HR_REGEX.matches(trimmed)) {
            blocks.add(MarkdownBlock.Divider)
            i++
            continue
        }

        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            blocks.add(
                MarkdownBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2].trim(),
                ),
            )
            i++
            continue
        }

        if (trimmed.contains('|') && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1])) {
            val headers = splitMarkdownTableRow(line)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().isNotEmpty() && lines[i].contains('|')) {
                rows.add(splitMarkdownTableRow(lines[i]))
                i++
            }
            blocks.add(MarkdownBlock.Table(headers = headers, rows = rows))
            continue
        }

        if (QUOTE_REGEX.matches(trimmed)) {
            val quoteLines = mutableListOf<String>()
            while (i < lines.size) {
                val qm = QUOTE_REGEX.matchEntire(lines[i].trim()) ?: break
                quoteLines.add(qm.groupValues[1])
                i++
            }
            var alertType: String? = null
            if (quoteLines.isNotEmpty()) {
                val am = ALERT_TAG_REGEX.matchEntire(quoteLines.first().trim())
                if (am != null) {
                    alertType = am.groupValues[1].uppercase()
                    quoteLines.removeAt(0)
                }
            }
            blocks.add(MarkdownBlock.Quote(text = quoteLines.joinToString("\n"), alertType = alertType))
            continue
        }

        if (BULLET_REGEX.matches(line)) {
            val items = mutableListOf<BulletItem>()
            while (i < lines.size) {
                val bm = BULLET_REGEX.matchEntire(lines[i]) ?: break
                val indent = (bm.groupValues[1].length / 2).coerceIn(0, 3)
                val rawBody = bm.groupValues[2].trim()
                val tm = TASK_PREFIX_REGEX.matchEntire(rawBody)
                if (tm != null) {
                    items.add(
                        BulletItem(
                            text = tm.groupValues[2].trim(),
                            indentLevel = indent,
                            checked = tm.groupValues[1].equals("x", ignoreCase = true),
                        ),
                    )
                } else {
                    items.add(BulletItem(text = rawBody, indentLevel = indent))
                }
                i++
            }
            blocks.add(MarkdownBlock.BulletList(items))
            continue
        }

        if (ORDERED_REGEX.matches(line)) {
            val items = mutableListOf<Pair<String, String>>()
            while (i < lines.size) {
                val om = ORDERED_REGEX.matchEntire(lines[i]) ?: break
                items.add(om.groupValues[1] to om.groupValues[2].trim())
                i++
            }
            blocks.add(MarkdownBlock.OrderedList(items))
            continue
        }

        val paraLines = mutableListOf<String>()
        while (i < lines.size) {
            val l = lines[i]
            val t = l.trim()
            if (t.isEmpty() ||
                FENCE_REGEX.matches(t) ||
                isMathBlockStart(t) ||
                HR_REGEX.matches(t) ||
                HEADING_REGEX.matches(t) ||
                QUOTE_REGEX.matches(t) ||
                BULLET_REGEX.matches(l) ||
                ORDERED_REGEX.matches(l) ||
                (t.contains('|') && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1]))
            ) {
                break
            }
            paraLines.add(l)
            i++
        }
        if (paraLines.isNotEmpty()) {
            blocks.add(MarkdownBlock.Paragraph(paraLines.joinToString("\n")))
        } else {
            i++
        }
    }

    return blocks
}

private val INLINE_TOKEN_REGEX = Regex(
    "`([^`\n]+)`|\\\\\\$|\\$\\$([^\n]+?)\\$\\$|\\\\\\((.+?)\\\\\\)|(?<!\\\\)\\$([^$\\n]+?)(?<!\\\\)\\$|\\*\\*\\*([^*\\n]+)\\*\\*\\*|\\*\\*([^*]+)\\*\\*|~~([^~\\n]+)~~|\\[([^\\]]+)]\\((https?://[^\\s)]+)\\)|\\[([^\\]]+)]\\(((?:file|conversation)://[^\\s)]+)\\)|\\*([^*\n]+)\\*",
)

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    colors: AgyPocketColors,
    baseFontSizeSp: Float = 15.5f,
    depth: Int = 0,
) {
    val wb = colors.workBuddy
    var cursor = 0
    while (cursor < text.length) {
        val match = INLINE_TOKEN_REGEX.find(text, cursor) ?: break
        val range = match.range
        if (range.first > cursor) {
            append(text.substring(cursor, range.first))
        }
        val fullToken = match.value
        val inlineCode = match.groups[1]?.value
        val doubleDollarMath = match.groups[2]?.value
        val parenMath = match.groups[3]?.value
        val dollarMath = match.groups[4]?.value
        val boldItalicText = match.groups[5]?.value
        val boldText = match.groups[6]?.value
        val strikeText = match.groups[7]?.value
        val linkLabel = match.groups[8]?.value
        val linkUrl = match.groups[9]?.value
        val fileLabel = match.groups[10]?.value
        val italicText = match.groups[12]?.value

        when {
            inlineCode != null -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (baseFontSizeSp - 2.2f).coerceAtLeast(12f).sp,
                        background = colors.inlineCodeBg,
                        color = wb.inkPrimary,
                    ),
                ) {
                    append(" $inlineCode ")
                }
                cursor = range.last + 1
            }

            fullToken == "\\$" -> {
                append("$")
                cursor = range.last + 1
            }

            doubleDollarMath != null -> {
                appendInlineLatexMath(doubleDollarMath, colors, baseFontSizeSp)
                cursor = range.last + 1
            }

            parenMath != null -> {
                appendInlineLatexMath(parenMath, colors, baseFontSizeSp)
                cursor = range.last + 1
            }

            dollarMath != null -> {
                if (isLikelyInlineMath(dollarMath)) {
                    appendInlineLatexMath(dollarMath, colors, baseFontSizeSp)
                    cursor = range.last + 1
                } else {
                    // Preserve currency `$` and advance only past the single `$` so later `$math$` still parses
                    append("$")
                    cursor = range.first + 1
                }
            }

            boldItalicText != null -> {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.SemiBold,
                        fontStyle = FontStyle.Italic,
                        color = wb.inkPrimary,
                    ),
                ) {
                    if (depth < 2) appendInlineMarkdown(boldItalicText, colors, baseFontSizeSp, depth + 1) else append(boldItalicText)
                }
                cursor = range.last + 1
            }

            boldText != null -> {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = wb.inkPrimary)) {
                    if (depth < 2) appendInlineMarkdown(boldText, colors, baseFontSizeSp, depth + 1) else append(boldText)
                }
                cursor = range.last + 1
            }

            strikeText != null -> {
                withStyle(
                    SpanStyle(
                        color = wb.inkTertiary,
                        textDecoration = TextDecoration.LineThrough,
                    ),
                ) {
                    if (depth < 2) appendInlineMarkdown(strikeText, colors, baseFontSizeSp, depth + 1) else append(strikeText)
                }
                cursor = range.last + 1
            }

            linkLabel != null && linkUrl != null -> {
                pushLink(
                    LinkAnnotation.Url(
                        url = linkUrl,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = wb.linkBlue,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                    ),
                )
                append(linkLabel)
                pop()
                cursor = range.last + 1
            }

            fileLabel != null -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (baseFontSizeSp - 2.2f).coerceAtLeast(12f).sp,
                        fontWeight = FontWeight.Medium,
                        background = wb.emeraldSoft,
                        color = wb.emerald,
                    ),
                ) {
                    append(" $fileLabel ")
                }
                cursor = range.last + 1
            }

            italicText != null -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    if (depth < 2) appendInlineMarkdown(italicText, colors, baseFontSizeSp, depth + 1) else append(italicText)
                }
                cursor = range.last + 1
            }

            else -> {
                append(fullToken)
                cursor = range.last + 1
            }
        }
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

fun buildInlineMarkdown(
    text: String,
    colors: AgyPocketColors,
    baseFontSizeSp: Float = 15.5f,
): AnnotatedString = buildAnnotatedString {
    appendInlineMarkdown(text, colors, baseFontSizeSp = baseFontSizeSp, depth = 0)
}

@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    bodyFontSizeSp: Float = 15.5f,
    lineHeightSp: Float = 25f,
) {
    val c = AgyPocketThemeTokens.colors
    val p = LocalWorkBuddyPalette.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val scaleDelta = bodyFontSizeSp - 15.5f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val fontSize = when (block.level) {
                        1 -> (18.5f + scaleDelta).sp
                        2 -> (17f + scaleDelta).sp
                        3 -> (16f + scaleDelta).sp
                        else -> (15f + scaleDelta).sp
                    }
                    Text(
                        text = buildInlineMarkdown(block.text, c, bodyFontSizeSp),
                        color = if (block.level <= 3) p.inkPrimary else p.inkSecondary,
                        fontSize = fontSize,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = (24f + scaleDelta).sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                is MarkdownBlock.Divider -> {
                    HorizontalDivider(
                        color = p.hairline,
                        thickness = 0.8.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, c, bodyFontSizeSp),
                        color = p.inkPrimary,
                        fontSize = bodyFontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                    )
                }

                is MarkdownBlock.MathBlock -> {
                    LatexBlockMathView(
                        latex = block.latex,
                        bodyFontSizeSp = bodyFontSizeSp,
                    )
                }

                is MarkdownBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        block.items.forEach { item ->
                            Row(
                                modifier = Modifier.padding(start = (item.indentLevel * 14).dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                if (item.checked != null) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .size(15.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (item.checked) p.emerald else p.muted)
                                            .then(
                                                if (!item.checked) {
                                                    Modifier.border(1.dp, p.subtleBorder, RoundedCornerShape(4.dp))
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (item.checked) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = p.inkInverse,
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = if (item.indentLevel > 0) "◦" else "•",
                                        color = p.inkTertiary,
                                        fontSize = bodyFontSizeSp.sp,
                                        lineHeight = lineHeightSp.sp,
                                    )
                                }
                                Text(
                                    text = buildInlineMarkdown(item.text, c, bodyFontSizeSp),
                                    color = p.inkPrimary,
                                    fontSize = bodyFontSizeSp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.OrderedList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        block.items.forEach { (num, item) ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = num,
                                    color = p.inkTertiary,
                                    fontSize = (bodyFontSizeSp - 1f).sp,
                                    lineHeight = lineHeightSp.sp,
                                    style = TabularNumStyle,
                                )
                                Text(
                                    text = buildInlineMarkdown(item, c, bodyFontSizeSp),
                                    color = p.inkPrimary,
                                    fontSize = bodyFontSizeSp.sp,
                                    lineHeight = lineHeightSp.sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.Quote -> {
                    val barColor = when (block.alertType) {
                        "WARNING" -> p.warnAmber
                        "CAUTION" -> p.dangerRed
                        else -> p.emerald
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                            .background(p.muted)
                            .drawBehind {
                                drawLine(
                                    color = barColor,
                                    start = Offset(0f, 0f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = 3.dp.toPx(),
                                )
                            }
                            .padding(start = 13.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (!block.alertType.isNullOrBlank()) {
                                Text(
                                    text = block.alertType,
                                    color = barColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = buildInlineMarkdown(block.text, c, (bodyFontSizeSp - 1f).coerceAtLeast(12f)),
                                color = p.inkSecondary,
                                fontSize = (bodyFontSizeSp - 1f).sp,
                                lineHeight = (lineHeightSp - 2f).sp,
                            )
                        }
                    }
                }

                is MarkdownBlock.Table -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = p.surface,
                        border = BorderStroke(1.dp, p.subtleBorder),
                        shadowElevation = if (p.isDark) 0.dp else 1.5.dp,
                    ) {
                        Column(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(p.muted)
                                    .padding(vertical = 8.dp, horizontal = 11.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                block.headers.forEach { header ->
                                    Text(
                                        text = buildInlineMarkdown(header, c, (bodyFontSizeSp - 2f).coerceAtLeast(12f)),
                                        color = p.inkPrimary,
                                        fontSize = (bodyFontSizeSp - 2f).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.widthIn(min = 78.dp, max = 200.dp),
                                    )
                                }
                            }
                            block.rows.forEach { row ->
                                HorizontalDivider(color = p.hairline, thickness = 0.7.dp)
                                Row(
                                    modifier = Modifier.padding(vertical = 7.5.dp, horizontal = 11.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    block.headers.indices.forEach { colIdx ->
                                        Text(
                                            text = buildInlineMarkdown(
                                                row.getOrNull(colIdx).orEmpty(),
                                                c,
                                                (bodyFontSizeSp - 2f).coerceAtLeast(12f),
                                            ),
                                            color = p.inkSecondary,
                                            fontSize = (bodyFontSizeSp - 2f).sp,
                                            lineHeight = (lineHeightSp - 4f).sp,
                                            modifier = Modifier.widthIn(min = 78.dp, max = 200.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    CodeBlockCard(language = block.language, code = block.code)
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
) {
    val p = LocalWorkBuddyPalette.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    val shape = RoundedCornerShape(WorkBuddyRadii.CodeBlock)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.codeBg)
            .border(1.dp, Color(0x14FFFFFF), shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.codeHeaderBg)
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = language.ifBlank { "code" },
                color = Color(0xFFA0A8B8),
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Row(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x14FFFFFF))
                    .clickable {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("code", code)))
                            copied = true
                        }
                    }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = "复制代码",
                    tint = if (copied) p.emeraldBright else Color(0xFFE2E6EE),
                    modifier = Modifier.size(12.5.dp),
                )
                Text(
                    text = if (copied) "已复制" else "复制",
                    color = if (copied) p.emeraldBright else Color(0xFFE2E6EE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(13.dp),
        ) {
            Text(
                text = code,
                style = MonoCodeStyle,
                color = p.codeText,
            )
        }
    }
}
