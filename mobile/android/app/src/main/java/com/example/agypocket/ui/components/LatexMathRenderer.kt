package com.example.agypocket.ui.components

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agypocket.ui.theme.AgyPocketColors
import com.example.agypocket.ui.theme.AgyPocketThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed class MathNode {
    data class Group(val children: List<MathNode>) : MathNode()
    data class TextRun(
        val text: String,
        val italic: Boolean = false,
        val bold: Boolean = false,
        val monospace: Boolean = false,
    ) : MathNode()
    data class Operator(val symbol: String, val big: Boolean = false) : MathNode()
    data class Fraction(val numerator: List<MathNode>, val denominator: List<MathNode>) : MathNode()
    data class Sqrt(val index: List<MathNode>? = null, val body: List<MathNode>) : MathNode()
    data class SubSup(
        val base: MathNode,
        val sub: List<MathNode>? = null,
        val sup: List<MathNode>? = null,
    ) : MathNode()
    data class Delimited(val left: String, val right: String, val body: List<MathNode>) : MathNode()
    data class Accent(val kind: String, val body: List<MathNode>) : MathNode()
    data class Matrix(val env: String, val rows: List<List<List<MathNode>>>) : MathNode()
    data class Space(val widthEm: Float = 0.25f) : MathNode()
}

private val LATEX_SYMBOLS: Map<String, String> = mapOf(
    // Greek lowercase
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
    "epsilon" to "ϵ", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
    "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
    "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
    "pi" to "π", "varpi" to "ϖ", "rho" to "ρ", "varrho" to "ϱ",
    "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
    "phi" to "ϕ", "varphi" to "φ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
    // Greek uppercase
    "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
    "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
    "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
    // Arithmetic & relations
    "times" to "×", "div" to "÷", "cdot" to "·", "cdots" to "⋯", "ldots" to "…", "dots" to "…",
    "pm" to "±", "mp" to "∓", "ast" to "∗", "star" to "⋆", "circ" to "∘", "bullet" to "•",
    "approx" to "≈", "sim" to "∼", "simeq" to "≃", "cong" to "≅", "equiv" to "≡",
    "neq" to "≠", "ne" to "≠", "le" to "≤", "leq" to "≤", "ge" to "≥", "geq" to "≥",
    "ll" to "≪", "gg" to "≫", "propto" to "∝", "triangleq" to "≜", "doteq" to "≐",
    // Calculus, sets & logic
    "infty" to "∞", "partial" to "∂", "nabla" to "∇", "hbar" to "ℏ", "ell" to "ℓ",
    "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ", "emptyset" to "∅", "varnothing" to "∅",
    "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂", "subseteq" to "⊆",
    "supset" to "⊃", "supseteq" to "⊇", "cup" to "∪", "cap" to "∩", "setminus" to "∖",
    "forall" to "∀", "exists" to "∃", "neg" to "¬", "lnot" to "¬",
    "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨",
    "oplus" to "⊕", "otimes" to "⊗", "perp" to "⊥", "parallel" to "∥", "angle" to "∠",
    "triangle" to "△", "degree" to "°", "prime" to "′",
    // Arrows
    "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←",
    "leftrightarrow" to "↔", "Rightarrow" to "⇒", "Leftarrow" to "⇐",
    "Leftrightarrow" to "⇔", "iff" to "⇔", "implies" to "⇒", "mapsto" to "↦",
    "uparrow" to "↑", "downarrow" to "↓", "longrightarrow" to "⟶",
    // Punctuation / braces
    "{" to "{", "}" to "}", "%" to "%", "&" to "&", "#" to "#", "_" to "_", "$" to "$",
    "langle" to "⟨", "rangle" to "⟩", "lceil" to "⌈", "rceil" to "⌉",
    "lfloor" to "⌊", "rfloor" to "⌋", "lvert" to "|", "rvert" to "|",
    "lVert" to "‖", "rVert" to "‖", "vert" to "|", "Vert" to "‖", "backslash" to "\\",
    "therefore" to "∴", "because" to "∵",
)

private val BIG_OPERATORS: Map<String, String> = mapOf(
    "sum" to "∑", "prod" to "∏", "coprod" to "∐",
    "int" to "∫", "iint" to "∬", "iiint" to "∭", "oint" to "∮",
    "bigcup" to "⋃", "bigcap" to "⋂", "bigoplus" to "⨁", "bigotimes" to "⨂",
)

private val NAMED_FUNCTIONS: Set<String> = setOf(
    "sin", "cos", "tan", "cot", "sec", "csc",
    "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh",
    "log", "ln", "lg", "exp", "lim", "limsup", "liminf",
    "max", "min", "sup", "inf", "arg", "det", "dim", "gcd", "ker", "Pr", "mod", "deg",
)

private val SPACED_OPERATORS: Set<String> = setOf(
    "=", "+", "−", "<", ">", "≤", "≥", "≠", "≈", "≡", "∼", "≃", "≅", "∝",
    "×", "÷", "±", "∓", "→", "←", "↔", "⇒", "⇐", "⇔", "↦", "∈", "∉",
    "⊂", "⊆", "⊃", "⊇", "∪", "∩", "∧", "∨", "≪", "≫",
)

private val CJK_CHAR_REGEX = Regex("[\\u4E00-\\u9FFF\\u3000-\\u303F\\uFF00-\\uFFEF]")
private val MATH_HINT_REGEX = Regex("[\\\\^_=+*/<>|±×÷≈≠≤≥]|^[a-zA-Z][a-zA-Z0-9_^{}().,'\\s-]{0,32}$")

/**
 * Guard against falsely treating currency spans like "$12.50 和 $25.00" as inline LaTeX math.
 */
fun isLikelyInlineMath(rawInner: String): Boolean {
    val s = rawInner.trim()
    if (s.isEmpty() || s.contains('\n')) return false
    // Reject leading/trailing whitespace right inside single $...$ per KaTeX/Pandoc convention
    if (rawInner.first().isWhitespace() || rawInner.last().isWhitespace()) return false
    // Currency guard: starts with digit and contains CJK outside \text{...} without LaTeX commands/operators
    if (s.first().isDigit() && CJK_CHAR_REGEX.containsMatchIn(s) && !s.contains('\\')) {
        return false
    }
    if (s.first().isDigit() && !MATH_HINT_REGEX.containsMatchIn(s)) {
        return false
    }
    // Reject natural Chinese prose trapped between two prices (unless using \text / \mathrm / math commands)
    if (CJK_CHAR_REGEX.containsMatchIn(s) && !s.contains('\\')) {
        return false
    }
    return true
}

private class LatexParser(private val src: String) {
    private var pos = 0

    fun parseAll(stopTokens: Set<String> = emptySet()): List<MathNode> {
        val out = mutableListOf<MathNode>()
        while (pos < src.length) {
            if (stopTokens.isNotEmpty() && matchesStopToken(stopTokens)) break
            val node = parseAtomWithScripts()
            if (node != null) out.add(node)
        }
        return out
    }

    private fun matchesStopToken(stops: Set<String>): Boolean {
        for (tok in stops) {
            if (src.startsWith(tok, pos)) return true
        }
        return false
    }

    private fun skipSpaces() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun parseAtomWithScripts(): MathNode? {
        val base = parseAtom() ?: return null
        var sub: List<MathNode>? = null
        var sup: List<MathNode>? = null

        while (true) {
            val saved = pos
            skipSpaces()
            if (pos >= src.length) {
                pos = saved
                break
            }
            val ch = src[pos]
            if (ch == '_' && sub == null) {
                pos++
                sub = parseRequiredArg()
            } else if (ch == '^' && sup == null) {
                pos++
                sup = parseRequiredArg()
            } else if (ch == '\'') {
                // Prime notation x' or x''
                var primes = 0
                while (pos < src.length && src[pos] == '\'') {
                    primes++
                    pos++
                }
                val primeStr = "′".repeat(primes)
                val existing = sup.orEmpty()
                sup = existing + MathNode.TextRun(primeStr, italic = false)
            } else {
                pos = saved
                break
            }
        }

        if (sub == null && sup == null) return base
        // Special case: ^\circ -> degree sign °
        if (sub == null && sup != null && sup.size == 1) {
            val only = sup.first()
            if (only is MathNode.TextRun && (only.text == "∘" || only.text == "°")) {
                return MathNode.Group(listOf(base, MathNode.TextRun("°", italic = false)))
            }
        }
        return MathNode.SubSup(base = base, sub = sub, sup = sup)
    }

    private fun parseAtom(): MathNode? {
        skipSpaces()
        if (pos >= src.length) return null
        val ch = src[pos]

        return when {
            ch == '{' -> {
                pos++
                val inner = parseAll(setOf("}"))
                if (pos < src.length && src[pos] == '}') pos++
                if (inner.size == 1) inner[0] else MathNode.Group(inner)
            }
            ch == '}' -> {
                pos++
                null
            }
            ch == '\\' -> parseCommand()
            ch == '~' -> {
                pos++
                MathNode.Space(0.28f)
            }
            ch == '-' -> {
                pos++
                MathNode.Operator("−")
            }
            ch in "+=<>" -> {
                pos++
                MathNode.Operator(ch.toString())
            }
            ch == '/' -> {
                pos++
                MathNode.TextRun(" / ", italic = false)
            }
            ch in ",;:!()[]" -> {
                pos++
                MathNode.TextRun(if (ch == ',') ", " else ch.toString(), italic = false)
            }
            ch.isDigit() -> {
                val start = pos
                while (pos < src.length && (src[pos].isDigit() || (src[pos] == '.' && pos + 1 < src.length && src[pos + 1].isDigit()))) {
                    pos++
                }
                MathNode.TextRun(src.substring(start, pos), italic = false)
            }
            ch.isLetter() -> {
                pos++
                val isLatin = ch in 'a'..'z' || ch in 'A'..'Z'
                MathNode.TextRun(ch.toString(), italic = isLatin)
            }
            else -> {
                pos++
                MathNode.TextRun(ch.toString(), italic = false)
            }
        }
    }

    private fun parseRequiredArg(): List<MathNode> {
        skipSpaces()
        if (pos >= src.length) return emptyList()
        if (src[pos] == '{') {
            pos++
            val inner = parseAll(setOf("}"))
            if (pos < src.length && src[pos] == '}') pos++
            return inner
        }
        val single = parseAtom()
        return if (single != null) listOf(single) else emptyList()
    }

    private fun parseOptionalBracketArg(): List<MathNode>? {
        val saved = pos
        skipSpaces()
        if (pos < src.length && src[pos] == '[') {
            pos++
            val inner = parseAll(setOf("]"))
            if (pos < src.length && src[pos] == ']') pos++
            return inner
        }
        pos = saved
        return null
    }

    private fun parseRawBraceText(): String {
        skipSpaces()
        if (pos >= src.length) return ""
        if (src[pos] != '{') {
            val c = src[pos]
            pos++
            return c.toString()
        }
        pos++
        val sb = StringBuilder()
        var depth = 1
        while (pos < src.length && depth > 0) {
            val c = src[pos++]
            when {
                c == '\\' && pos < src.length -> {
                    val next = src[pos++]
                    if (next in "{}%&_$# ") sb.append(next) else sb.append('\\').append(next)
                }
                c == '{' -> {
                    depth++
                    sb.append(c)
                }
                c == '}' -> {
                    depth--
                    if (depth > 0) sb.append(c)
                }
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun parseDelimiterToken(): String {
        skipSpaces()
        if (pos >= src.length) return ""
        val ch = src[pos]
        if (ch == '.') {
            pos++
            return ""
        }
        if (ch == '\\') {
            pos++
            if (pos >= src.length) return ""
            val cmd = readCommandName()
            return LATEX_SYMBOLS[cmd] ?: cmd
        }
        pos++
        return ch.toString()
    }

    private fun readCommandName(): String {
        if (pos >= src.length) return ""
        val first = src[pos]
        if (!first.isLetter()) {
            pos++
            return first.toString()
        }
        val start = pos
        while (pos < src.length && src[pos].isLetter()) pos++
        return src.substring(start, pos)
    }

    private fun parseCommand(): MathNode? {
        pos++ // consume '\'
        if (pos >= src.length) return null
        val cmd = readCommandName()

        return when (cmd) {
            "\\", "newline" -> MathNode.TextRun("\n", italic = false)
            ",", ":" -> MathNode.Space(0.18f)
            ";", " " -> MathNode.Space(0.28f)
            "quad" -> MathNode.Space(0.75f)
            "qquad" -> MathNode.Space(1.3f)
            "!" -> null
            "displaystyle", "textstyle", "scriptstyle", "limits", "nolimits", "big", "Big", "bigg", "Bigg" -> null

            "frac", "dfrac", "tfrac", "cfrac" -> {
                val num = parseRequiredArg()
                val den = parseRequiredArg()
                MathNode.Fraction(num, den)
            }

            "sqrt" -> {
                val idx = parseOptionalBracketArg()
                val body = parseRequiredArg()
                MathNode.Sqrt(idx, body)
            }

            "text", "textrm", "mathrm", "operatorname", "mbox" -> {
                val raw = parseRawBraceText()
                MathNode.TextRun(raw, italic = false)
            }

            "mathbf", "textbf", "boldsymbol", "bm" -> {
                val raw = parseRawBraceText()
                MathNode.TextRun(raw, italic = false, bold = true)
            }

            "mathit", "textit" -> {
                val raw = parseRawBraceText()
                MathNode.TextRun(raw, italic = true)
            }

            "texttt" -> {
                val raw = parseRawBraceText()
                MathNode.TextRun(raw, italic = false, monospace = true)
            }

            "mathbb", "mathcal", "mathfrak" -> {
                val raw = parseRawBraceText()
                val mapped = if (cmd == "mathbb") mapBlackboardBold(raw) else raw
                MathNode.TextRun(mapped, italic = false, bold = cmd == "mathbb")
            }

            "overline", "bar", "vec", "hat", "widehat", "tilde", "widetilde", "dot", "ddot" -> {
                val body = parseRequiredArg()
                MathNode.Accent(cmd, body)
            }

            "left" -> {
                val leftDelim = parseDelimiterToken()
                val body = parseAll(setOf("\\right"))
                var rightDelim = ""
                if (src.startsWith("\\right", pos)) {
                    pos += "\\right".length
                    rightDelim = parseDelimiterToken()
                }
                MathNode.Delimited(leftDelim, rightDelim, body)
            }

            "right" -> {
                // Orphan \right
                val d = parseDelimiterToken()
                if (d.isEmpty()) null else MathNode.TextRun(d, italic = false)
            }

            "begin" -> {
                val env = parseRawBraceText().trim()
                parseEnvironment(env)
            }

            else -> {
                val bigOp = BIG_OPERATORS[cmd]
                if (bigOp != null) {
                    MathNode.Operator(bigOp, big = true)
                } else if (cmd in NAMED_FUNCTIONS) {
                    MathNode.TextRun(cmd, italic = false)
                } else {
                    val sym = LATEX_SYMBOLS[cmd]
                    if (sym != null) {
                        if (sym in SPACED_OPERATORS) MathNode.Operator(sym)
                        else MathNode.TextRun(sym, italic = false)
                    } else {
                        // Graceful unknown command fallback: render readable name without raw backslash clutter
                        MathNode.TextRun(cmd, italic = false)
                    }
                }
            }
        }
    }

    private fun parseEnvironment(env: String): MathNode {
        val endToken = "\\end{$env}"
        val rows = mutableListOf<List<List<MathNode>>>()
        var currentRow = mutableListOf<List<MathNode>>()
        var currentCell = mutableListOf<MathNode>()

        while (pos < src.length) {
            if (src.startsWith(endToken, pos)) {
                pos += endToken.length
                break
            }
            if (src.startsWith("\\\\", pos)) {
                pos += 2
                currentRow.add(currentCell)
                rows.add(currentRow)
                currentRow = mutableListOf()
                currentCell = mutableListOf()
                continue
            }
            if (src[pos] == '&') {
                pos++
                currentRow.add(currentCell)
                currentCell = mutableListOf()
                continue
            }
            val node = parseAtomWithScripts()
            if (node != null) currentCell.add(node)
        }
        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentCell)
            rows.add(currentRow)
        }
        return MathNode.Matrix(env = env, rows = rows)
    }

    private fun mapBlackboardBold(s: String): String = buildString {
        for (c in s) {
            append(
                when (c) {
                    'R' -> "ℝ"
                    'N' -> "ℕ"
                    'Z' -> "ℤ"
                    'Q' -> "ℚ"
                    'C' -> "ℂ"
                    'E' -> "𝔼"
                    'P' -> "ℙ"
                    else -> c.toString()
                },
            )
        }
    }
}

fun parseLatexMath(raw: String): List<MathNode> = LatexParser(raw.trim()).parseAll()

/**
 * Render inline LaTeX math cleanly into Compose [AnnotatedString] with math serif typography,
 * italicized Latin variables, upright units/numbers, and native superscript/subscript baseline shift.
 */
fun AnnotatedString.Builder.appendInlineLatexMath(
    latex: String,
    colors: AgyPocketColors,
    baseFontSizeSp: Float = 15.5f,
) {
    val nodes = parseLatexMath(latex)
    appendInlineNodes(nodes, colors, baseFontSizeSp, scriptLevel = 0)
}

private fun isCompoundForFraction(nodes: List<MathNode>): Boolean {
    if (nodes.size <= 1) return false
    return nodes.any { it is MathNode.Operator || it is MathNode.Fraction }
}

private fun AnnotatedString.Builder.appendInlineNodes(
    nodes: List<MathNode>,
    colors: AgyPocketColors,
    fontSizeSp: Float,
    scriptLevel: Int,
) {
    nodes.forEach { node ->
        when (node) {
            is MathNode.Group -> appendInlineNodes(node.children, colors, fontSizeSp, scriptLevel)
            is MathNode.Space -> append(if (node.widthEm >= 0.6f) "  " else " ")
            is MathNode.TextRun -> {
                val style = SpanStyle(
                    fontFamily = if (node.monospace) FontFamily.Monospace else FontFamily.Serif,
                    fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (node.bold) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = fontSizeSp.sp,
                    color = colors.textPrimary,
                )
                withStyle(style) { append(node.text) }
            }
            is MathNode.Operator -> {
                val pad = if (node.big || scriptLevel > 0) "" else " "
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Serif,
                        fontSize = (if (node.big) fontSizeSp * 1.15f else fontSizeSp).sp,
                        color = colors.textPrimary,
                    ),
                ) {
                    append("$pad${node.symbol}$pad")
                }
            }
            is MathNode.Fraction -> {
                val wrapNum = isCompoundForFraction(node.numerator)
                val wrapDen = isCompoundForFraction(node.denominator)
                if (wrapNum) append("(")
                appendInlineNodes(node.numerator, colors, fontSizeSp, scriptLevel)
                if (wrapNum) append(")")
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, color = colors.textSecondary)) {
                    append(" / ")
                }
                if (wrapDen) append("(")
                appendInlineNodes(node.denominator, colors, fontSizeSp, scriptLevel)
                if (wrapDen) append(")")
            }
            is MathNode.Sqrt -> {
                if (!node.index.isNullOrEmpty()) {
                    withStyle(
                        SpanStyle(
                            fontSize = (fontSizeSp * 0.68f).sp,
                            baselineShift = BaselineShift.Superscript,
                            fontFamily = FontFamily.Serif,
                        ),
                    ) {
                        appendInlineNodes(node.index, colors, fontSizeSp * 0.68f, scriptLevel + 1)
                    }
                }
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = fontSizeSp.sp)) {
                    append("√(")
                }
                appendInlineNodes(node.body, colors, fontSizeSp, scriptLevel)
                withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = fontSizeSp.sp)) {
                    append(")")
                }
            }
            is MathNode.SubSup -> {
                appendInlineNodes(listOf(node.base), colors, fontSizeSp, scriptLevel)
                val scriptSize = (fontSizeSp * 0.72f).coerceAtLeast(10f)
                if (!node.sub.isNullOrEmpty()) {
                    withStyle(
                        SpanStyle(
                            fontSize = scriptSize.sp,
                            baselineShift = BaselineShift(-0.28f),
                            fontFamily = FontFamily.Serif,
                        ),
                    ) {
                        appendInlineNodes(node.sub, colors, scriptSize, scriptLevel + 1)
                    }
                }
                if (!node.sup.isNullOrEmpty()) {
                    withStyle(
                        SpanStyle(
                            fontSize = scriptSize.sp,
                            baselineShift = BaselineShift(0.36f),
                            fontFamily = FontFamily.Serif,
                        ),
                    ) {
                        appendInlineNodes(node.sup, colors, scriptSize, scriptLevel + 1)
                    }
                }
            }
            is MathNode.Delimited -> {
                if (node.left.isNotEmpty()) append(node.left)
                appendInlineNodes(node.body, colors, fontSizeSp, scriptLevel)
                if (node.right.isNotEmpty()) append(node.right)
            }
            is MathNode.Accent -> {
                appendInlineNodes(node.body, colors, fontSizeSp, scriptLevel)
                val comb = when (node.kind) {
                    "vec" -> "\u20D7"
                    "hat", "widehat" -> "\u0302"
                    "bar", "overline" -> "\u0304"
                    "tilde", "widetilde" -> "\u0303"
                    "dot" -> "\u0307"
                    "ddot" -> "\u0308"
                    else -> ""
                }
                if (comb.isNotEmpty()) append(comb)
            }
            is MathNode.Matrix -> {
                node.rows.forEachIndexed { rIdx, row ->
                    if (rIdx > 0) append("; ")
                    row.forEachIndexed { cIdx, cell ->
                        if (cIdx > 0) append(", ")
                        appendInlineNodes(cell, colors, fontSizeSp, scriptLevel)
                    }
                }
            }
        }
    }
}

/**
 * Publication-style native Jetpack Compose renderer for display/block LaTeX math (`$$...$$` / `\[...\]`).
 * Supports true vertical stacked fractions, radical overbars, visual superscript/subscript stacks,
 * matrices/cases, horizontal scrolling for wide equations, and one-tap LaTeX source copy.
 */
@Composable
fun LatexBlockMathView(
    latex: String,
    bodyFontSizeSp: Float = 15.5f,
    modifier: Modifier = Modifier,
) {
    val c = AgyPocketThemeTokens.colors
    val nodes = remember(latex) { parseLatexMath(latex) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(latex) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    val mathFontSize = (bodyFontSizeSp + 1.0f).coerceIn(14.5f, 20f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = c.surfaceSubtle,
        border = BorderStroke(0.7.dp, c.border),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 34.dp, top = 13.dp, bottom = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                MathNodeRow(nodes = nodes, fontSizeSp = mathFontSize, textColor = c.textPrimary)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("latex", latex)))
                            copied = true
                        }
                    }
                    .padding(4.dp),
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = "复制公式",
                    tint = if (copied) c.statusOk else c.textMuted.copy(alpha = 0.65f),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun MathNodeRow(
    nodes: List<MathNode>,
    fontSizeSp: Float,
    textColor: Color,
) {
    // Split on explicit linebreaks (\n from `\\`) so multi-line display equations stack cleanly
    val lines = remember(nodes) { splitMathLines(nodes) }
    if (lines.size > 1) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            lines.forEach { lineNodes ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    lineNodes.forEach { node ->
                        MathNodeView(node = node, fontSizeSp = fontSizeSp, textColor = textColor)
                    }
                }
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            nodes.forEach { node ->
                MathNodeView(node = node, fontSizeSp = fontSizeSp, textColor = textColor)
            }
        }
    }
}

private fun splitMathLines(nodes: List<MathNode>): List<List<MathNode>> {
    val result = mutableListOf<MutableList<MathNode>>()
    var cur = mutableListOf<MathNode>()
    for (n in nodes) {
        if (n is MathNode.TextRun && n.text == "\n") {
            result.add(cur)
            cur = mutableListOf()
        } else {
            cur.add(n)
        }
    }
    if (cur.isNotEmpty() || result.isEmpty()) result.add(cur)
    return result
}

@Composable
private fun MathNodeView(
    node: MathNode,
    fontSizeSp: Float,
    textColor: Color,
) {
    when (node) {
        is MathNode.Group -> MathNodeRow(nodes = node.children, fontSizeSp = fontSizeSp, textColor = textColor)

        is MathNode.Space -> Spacer(modifier = Modifier.width((fontSizeSp * node.widthEm).dp))

        is MathNode.TextRun -> {
            if (node.text.isEmpty() || node.text == "\n") return
            Text(
                text = node.text,
                color = textColor,
                fontFamily = if (node.monospace) FontFamily.Monospace else FontFamily.Serif,
                fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (node.bold) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.25f).sp,
                maxLines = 1,
            )
        }

        is MathNode.Operator -> {
            Text(
                text = node.symbol,
                color = textColor,
                fontFamily = FontFamily.Serif,
                fontSize = (if (node.big) fontSizeSp * 1.45f else fontSizeSp).sp,
                lineHeight = (if (node.big) fontSizeSp * 1.55f else fontSizeSp * 1.25f).sp,
                modifier = Modifier.padding(horizontal = if (node.big) 3.dp else 4.dp),
                maxLines = 1,
            )
        }

        is MathNode.Fraction -> {
            val childSize = (fontSizeSp * 0.86f).coerceAtLeast(11.5f)
            Column(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MathNodeRow(nodes = node.numerator, fontSizeSp = childSize, textColor = textColor)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.1.dp)
                        .background(textColor.copy(alpha = 0.82f)),
                )
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MathNodeRow(nodes = node.denominator, fontSizeSp = childSize, textColor = textColor)
                }
            }
        }

        is MathNode.Sqrt -> {
            val idxSize = (fontSizeSp * 0.62f).coerceAtLeast(9.5f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 2.dp),
            ) {
                if (!node.index.isNullOrEmpty()) {
                    Box(modifier = Modifier.padding(bottom = (fontSizeSp * 0.55f).dp)) {
                        MathNodeRow(nodes = node.index, fontSizeSp = idxSize, textColor = textColor)
                    }
                }
                Text(
                    text = "√",
                    color = textColor,
                    fontFamily = FontFamily.Serif,
                    fontSize = (fontSizeSp * 1.18f).sp,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .drawBehind {
                            drawLine(
                                color = textColor.copy(alpha = 0.85f),
                                start = Offset(0f, 1.dp.toPx()),
                                end = Offset(size.width, 1.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        .padding(start = 2.dp, end = 3.dp, top = 2.dp),
                ) {
                    MathNodeRow(nodes = node.body, fontSizeSp = fontSizeSp * 0.94f, textColor = textColor)
                }
            }
        }

        is MathNode.SubSup -> {
            val scriptSize = (fontSizeSp * 0.68f).coerceAtLeast(10f)
            val isBigOp = node.base is MathNode.Operator && node.base.big
            if (isBigOp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 3.dp),
                ) {
                    if (!node.sup.isNullOrEmpty()) {
                        MathNodeRow(nodes = node.sup, fontSizeSp = scriptSize, textColor = textColor)
                    }
                    MathNodeView(node = node.base, fontSizeSp = fontSizeSp, textColor = textColor)
                    if (!node.sub.isNullOrEmpty()) {
                        MathNodeRow(nodes = node.sub, fontSizeSp = scriptSize, textColor = textColor)
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MathNodeView(node = node.base, fontSizeSp = fontSizeSp, textColor = textColor)
                    if (!node.sup.isNullOrEmpty() && !node.sub.isNullOrEmpty()) {
                        Column(
                            modifier = Modifier.padding(start = 1.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            MathNodeRow(nodes = node.sup, fontSizeSp = scriptSize, textColor = textColor)
                            MathNodeRow(nodes = node.sub, fontSizeSp = scriptSize, textColor = textColor)
                        }
                    } else if (!node.sup.isNullOrEmpty()) {
                        Box(modifier = Modifier.padding(start = 1.dp, bottom = (fontSizeSp * 0.45f).dp)) {
                            MathNodeRow(nodes = node.sup, fontSizeSp = scriptSize, textColor = textColor)
                        }
                    } else if (!node.sub.isNullOrEmpty()) {
                        Box(modifier = Modifier.padding(start = 1.dp, top = (fontSizeSp * 0.38f).dp)) {
                            MathNodeRow(nodes = node.sub, fontSizeSp = scriptSize, textColor = textColor)
                        }
                    }
                }
            }
        }

        is MathNode.Delimited -> {
            val delimSize = fontSizeSp * 1.15f
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (node.left.isNotEmpty()) {
                    Text(
                        text = node.left,
                        color = textColor.copy(alpha = 0.88f),
                        fontFamily = FontFamily.Serif,
                        fontSize = delimSize.sp,
                        maxLines = 1,
                    )
                }
                MathNodeRow(nodes = node.body, fontSizeSp = fontSizeSp, textColor = textColor)
                if (node.right.isNotEmpty()) {
                    Text(
                        text = node.right,
                        color = textColor.copy(alpha = 0.88f),
                        fontFamily = FontFamily.Serif,
                        fontSize = delimSize.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        is MathNode.Accent -> {
            if (node.kind == "overline" || node.kind == "bar") {
                Box(
                    modifier = Modifier
                        .drawBehind {
                            drawLine(
                                color = textColor.copy(alpha = 0.85f),
                                start = Offset(0f, 1.dp.toPx()),
                                end = Offset(size.width, 1.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        .padding(top = 2.dp),
                ) {
                    MathNodeRow(nodes = node.body, fontSizeSp = fontSizeSp, textColor = textColor)
                }
            } else {
                val mark = when (node.kind) {
                    "vec" -> "→"
                    "hat", "widehat" -> "ˆ"
                    "tilde", "widetilde" -> "˜"
                    "dot" -> "·"
                    "ddot" -> "··"
                    else -> ""
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (mark.isNotEmpty()) {
                        Text(
                            text = mark,
                            color = textColor,
                            fontFamily = FontFamily.Serif,
                            fontSize = (fontSizeSp * 0.62f).sp,
                            lineHeight = (fontSizeSp * 0.62f).sp,
                        )
                    }
                    MathNodeRow(nodes = node.body, fontSizeSp = fontSizeSp, textColor = textColor)
                }
            }
        }

        is MathNode.Matrix -> {
            val (leftD, rightD) = when (node.env) {
                "pmatrix" -> "(" to ")"
                "bmatrix" -> "[" to "]"
                "Bmatrix" -> "{" to "}"
                "vmatrix" -> "|" to "|"
                "Vmatrix" -> "‖" to "‖"
                "cases" -> "{" to ""
                else -> "" to ""
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leftD.isNotEmpty()) {
                    Text(
                        text = leftD,
                        color = textColor.copy(alpha = 0.85f),
                        fontFamily = FontFamily.Serif,
                        fontSize = (fontSizeSp * (1.25f + (node.rows.size - 1).coerceAtLeast(0) * 0.35f)).sp,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalAlignment = if (node.env == "cases" || node.env == "aligned" || node.env == "align") {
                        Alignment.Start
                    } else {
                        Alignment.CenterHorizontally
                    },
                ) {
                    node.rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.forEach { cell ->
                                MathNodeRow(nodes = cell, fontSizeSp = fontSizeSp * 0.92f, textColor = textColor)
                            }
                        }
                    }
                }
                if (rightD.isNotEmpty()) {
                    Text(
                        text = rightD,
                        color = textColor.copy(alpha = 0.85f),
                        fontFamily = FontFamily.Serif,
                        fontSize = (fontSizeSp * (1.25f + (node.rows.size - 1).coerceAtLeast(0) * 0.35f)).sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}
