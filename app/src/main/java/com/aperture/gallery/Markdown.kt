package com.aperture.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme

@Composable
fun SimpleMarkdown(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = GlasmioTheme.colors.content
) {
    val lines = text.replace("\r\n", "\n").lines()
    Column(modifier = modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, raw ->
            val line = raw.trimEnd()
            when {
                line.isBlank() -> Spacer(Modifier.height(8.dp))
                line.startsWith("### ") -> MarkdownLine(line.removePrefix("### "), color, heading = 3)
                line.startsWith("## ") -> MarkdownLine(line.removePrefix("## "), color, heading = 2)
                line.startsWith("# ") -> MarkdownLine(line.removePrefix("# "), color, heading = 1)
                line.startsWith("> ") || line == ">" -> QuoteLine(line.removePrefix("> ").trimStart(), color)
                line.startsWith("- ") || line.startsWith("* ") -> BulletLine(line.drop(2), color)
                line.firstOrNull()?.isDigit() == true && line.contains(". ") -> {
                    val content = line.substringAfter(". ")
                    BulletLine(content, color, bullet = line.substringBefore(". ") + ".")
                }
                else -> MarkdownLine(line, color)
            }
            if (index != lines.lastIndex && line.isNotBlank()) Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun MarkdownLine(line: String, color: Color, heading: Int = 0) {
    val style = when (heading) {
        1 -> GlasmioTheme.textStyles.title3
        2 -> GlasmioTheme.textStyles.headline
        3 -> GlasmioTheme.textStyles.subheadline
        else -> GlasmioTheme.textStyles.body
    }
    Text(
        text = inlineMarkdown(line, color),
        color = color,
        style = style,
        modifier = if (heading > 0) Modifier.padding(top = 4.dp, bottom = 2.dp) else Modifier
    )
}

@Composable
private fun BulletLine(line: String, color: Color, bullet: String = "•") {
    androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
        Text(
            text = bullet,
            color = color,
            style = GlasmioTheme.textStyles.body,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = inlineMarkdown(line, color),
            color = color,
            style = GlasmioTheme.textStyles.body,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuoteLine(line: String, color: Color) {
    Text(
        text = inlineMarkdown(line, color),
        color = color.copy(alpha = 0.86f),
        style = GlasmioTheme.textStyles.body,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .drawBehind {
                drawRect(
                    color = color.copy(alpha = 0.35f),
                    topLeft = Offset.Zero,
                    size = Size(3.dp.toPx(), size.height)
                )
            }
            .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
    )
}

private fun inlineMarkdown(text: String, color: Color) = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(text.substring(i + 2, end)) }
                    i = end + 2
                } else { append("**"); i += 2 }
            }
            text.startsWith("`", i) -> {
                val end = text.indexOf("`", i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = color.copy(alpha = 0.10f))) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else { append("`"); i += 1 }
            }
            text.startsWith("[", i) -> {
                val close = text.indexOf("]", i + 1)
                val openParen = if (close >= 0 && close + 1 < text.length && text[close + 1] == '(') close + 1 else -1
                val closeParen = if (openParen >= 0) text.indexOf(")", openParen + 1) else -1
                if (close > i + 1 && closeParen > openParen) {
                    val label = text.substring(i + 1, close)
                    withStyle(SpanStyle(color = Color(0xFF7EB6FF))) { append(label) }
                    i = closeParen + 1
                } else { append("["); i += 1 }
            }
            else -> { append(text[i]); i += 1 }
        }
    }
}
