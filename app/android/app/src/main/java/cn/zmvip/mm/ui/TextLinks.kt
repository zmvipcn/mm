package cn.zmvip.mm.ui

import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

const val LINK_ANNOTATION = "mm-url"

private val urlPattern = Regex("""(?i)(https?://[^\s<>"']+|www\.[^\s<>"']+)""")
private val trailingChars = charArrayOf(
    ')', ',', '.', ';', ':', '!', '?',
    '，', '。', '；', '：', '！', '？', '）', '】', '》'
)

fun linkifyText(text: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
    var last = 0
    urlPattern.findAll(text).forEach { match ->
        val raw = match.value.trimEnd { it in trailingChars }
        if (raw.isEmpty()) return@forEach
        val start = match.range.first
        if (start > last) append(text.substring(last, start))
        val from = length
        append(raw)
        val url = if (raw.startsWith("http", ignoreCase = true)) raw else "https://$raw"
        addStringAnnotation(LINK_ANNOTATION, url, from, length)
        addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), from, length)
        last = start + raw.length
    }
    if (last < text.length) append(text.substring(last))
}

@Composable
fun LinkText(
    text: String,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    linkColor: Color = MaterialTheme.colorScheme.primary,
    onOpenUrl: (String) -> Unit
) {
    val annotated = remember(text, linkColor) { linkifyText(text, linkColor) }
    SelectionContainer {
        ClickableText(
            text = annotated,
            style = TextStyle(color = color, fontSize = fontSize, lineHeight = lineHeight),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
            onClick = { offset ->
                annotated.getStringAnnotations(LINK_ANNOTATION, offset, offset)
                    .firstOrNull()
                    ?.let { onOpenUrl(it.item) }
            }
        )
    }
}
