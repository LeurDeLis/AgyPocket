package com.example.agypocket

import com.example.agypocket.ui.components.MarkdownBlock
import com.example.agypocket.ui.components.MathNode
import com.example.agypocket.ui.components.buildInlineMarkdown
import com.example.agypocket.ui.components.formatRelativeTime
import com.example.agypocket.ui.components.formatShortPath
import com.example.agypocket.ui.components.isLikelyInlineMath
import com.example.agypocket.ui.components.parseLatexMath
import com.example.agypocket.ui.components.parseMarkdownBlocks
import com.example.agypocket.ui.theme.LightAgyPocketColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MarkdownParserTest {
    @Test
    fun parsesHeadingsListsQuotesAndCodeBlocks() {
        val md = """
            ## 架构概览
            普通段落内容

            - 第一项
            - 第二项

            > 引用说明

            ```kotlin
            fun greet() = "hi"
            ```
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(5, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals("架构概览", (blocks[0] as MarkdownBlock.Heading).text)
        assertTrue(blocks[1] is MarkdownBlock.Paragraph)
        assertEquals(listOf("第一项", "第二项"), (blocks[2] as MarkdownBlock.BulletList).items.map { it.text })
        assertEquals("引用说明", (blocks[3] as MarkdownBlock.Quote).text)
        val code = blocks[4] as MarkdownBlock.CodeBlock
        assertEquals("kotlin", code.language)
        assertEquals("""fun greet() = "hi"""", code.code)
    }

    @Test
    fun parsesTablesDividersTaskListsAlertsAndFileLinks() {
        val md = """
            #### 核验清单
            ---
            - [x] 支持表格
            - [ ] 待办项
            
            | 模块 | 状态 |
            | --- | --- |
            | Markdown | 正常 |
            
            > [!TIP]
            > 请查看 [ChatScreen.kt](file:///f:/11_AndroidStudioProject/AgyPocket/ChatScreen.kt)
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertEquals(5, blocks.size)
        assertEquals(4, (blocks[0] as MarkdownBlock.Heading).level)
        assertTrue(blocks[1] is MarkdownBlock.Divider)
        val tasks = (blocks[2] as MarkdownBlock.BulletList).items
        assertEquals(true, tasks[0].checked)
        assertEquals(false, tasks[1].checked)
        val table = blocks[3] as MarkdownBlock.Table
        assertEquals(listOf("模块", "状态"), table.headers)
        assertEquals(listOf("Markdown", "正常"), table.rows[0])
        val quote = blocks[4] as MarkdownBlock.Quote
        assertEquals("TIP", quote.alertType)

        val inline = buildInlineMarkdown("详见 [ChatScreen.kt](file:///f:/app/ChatScreen.kt)", LightAgyPocketColors).text
        assertTrue(inline.contains("ChatScreen.kt"))
        assertFalse(inline.contains("file:///"))

        val nested = buildInlineMarkdown("**桌面端插件 `v0.2.6`**：正常", LightAgyPocketColors).text
        assertTrue(nested.contains("v0.2.6"))
        assertFalse(nested.contains("`"))
    }

    @Test
    fun formatsShortPathsAndRelativeTime() {
        assertEquals("10_AI_App/agy-pocket", formatShortPath(listOf("""f:\10_AI_App\agy-pocket""")))
        assertEquals("本地对话记录", formatShortPath(emptyList()))

        val now = Instant.parse("2026-12-26T16:00:00Z")
        assertEquals("刚刚", formatRelativeTime("2026-12-26T15:59:30Z", now))
        assertEquals("5m", formatRelativeTime("2026-12-26T15:55:00Z", now))
        assertEquals("2h", formatRelativeTime("2026-12-26T14:00:00Z", now))
    }

    @Test
    fun parsesBlockAndInlineLatexMathWithoutCorruptingCurrencyOrCode() {
        val md = """
            因此电枢内阻必然满足：
            $${'$'}R < \frac{48\text{ V}}{5\text{ A}} = 9.6\text{ }\Omega$${'$'}
            在 12 V 供电下，启动电流必然大于 ${'$'}12 / 9.6 = 1.25\text{ A}${'$'}。

            \[
            E = \sqrt{m^2 c^4 + p^2 c^2}
            \]

            - 按数值关系 ${'$'}0.01499 \times 5 \div 2 \approx 0.03748${'$'} 对应转矩常数 ${'$'}K_t${'$'}
            - 折合 ${'$'}0.03748 / 4 = 0.00937\text{ N}\cdot\text{m}${'$'}
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        assertTrue(blocks.any { it is MarkdownBlock.MathBlock && it.latex.contains("\\frac{48\\text{ V}}{5\\text{ A}}") })
        assertTrue(blocks.any { it is MarkdownBlock.MathBlock && it.latex.contains("\\sqrt{m^2 c^4 + p^2 c^2}") })

        val ast = parseLatexMath("""R < \frac{48\text{ V}}{5\text{ A}} = 9.6\text{ }\Omega""")
        assertTrue(ast.any { it is MathNode.Fraction })

        val inline1 = buildInlineMarkdown("""按数值关系 ${'$'}0.01499 \times 5 \div 2 \approx 0.03748${'$'}，转矩常数 ${'$'}K_t${'$'}""", LightAgyPocketColors).text
        assertTrue(inline1.contains("×"))
        assertTrue(inline1.contains("÷"))
        assertTrue(inline1.contains("≈"))
        assertTrue(inline1.contains("Kt"))
        assertFalse(inline1.contains("\\times"))
        assertFalse(inline1.contains("$"))

        val inlineUnit = buildInlineMarkdown("""大于 ${'$'}0.03748 / 4 = 0.00937\text{ N}\cdot\text{m}${'$'}""", LightAgyPocketColors).text
        assertTrue(inlineUnit.contains("N·m"))
        assertFalse(inlineUnit.contains("\\text"))

        // Currency prices MUST NOT be falsely treated as inline math, and later math in same line MUST still render!
        assertFalse(isLikelyInlineMath("12.50 到 "))
        val mixedCurrency = buildInlineMarkdown("""花费 ${'$'}12.50 到 ${'$'}25.80，转矩常数 ${'$'}K_t${'$'}，代码 `${'$'}HOME`""", LightAgyPocketColors).text
        assertTrue(mixedCurrency.contains("$12.50"))
        assertTrue(mixedCurrency.contains("$25.80"))
        assertTrue(mixedCurrency.contains("Kt"))
        assertTrue(mixedCurrency.contains("\$HOME"))
    }
}
