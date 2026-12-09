package com.example.intelligence

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.atelier.LocalOrbitAesthetic
import com.example.atelier.chipShape
import kotlinx.coroutines.delay

private sealed interface MarkdownSegment {
    data class TextLines(val lines: List<String>) : MarkdownSegment
    data class CodeFence(val language: String, val code: String) : MarkdownSegment
}

@Composable
fun OrbitMarkdownText(
    markdown: String,
    textColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val context = LocalContext.current
    val segments = remember(markdown) { splitMarkdownSegments(markdown) }

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.forEach { segment ->
                when (segment) {
                    is MarkdownSegment.CodeFence -> {
                        MarkdownCodeBlockCard(
                            language = segment.language,
                            code = segment.code,
                            accentColor = accentColor,
                            onCopy = {
                                copyPlainTextToClipboard(context, segment.code, "Código copiado")
                            }
                        )
                    }

                    is MarkdownSegment.TextLines -> {
                        MarkdownLinesColumn(
                            lines = segment.lines,
                            textColor = textColor,
                            accentColor = accentColor,
                            codeBackground = c.backgroundSecondary.copy(alpha = if (c.isDark) 0.85f else 0.7f),
                            baseStyle = textStyle
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownLinesColumn(
    lines: List<String>,
    textColor: Color,
    accentColor: Color,
    codeBackground: Color,
    baseStyle: TextStyle
) {
    val c = LocalOrbitAesthetic.current.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trimEnd()
            when {
                trimmed.isBlank() -> {
                    Spacer(Modifier.height(2.dp))
                }

                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .height(1.dp)
                            .background(c.border.copy(alpha = 0.45f))
                    )
                }

                trimmed.startsWith("### ") -> {
                    Text(
                        text = buildInlineMarkdown(trimmed.drop(4), accentColor, codeBackground),
                        style = baseStyle.copy(
                            fontSize = (baseStyle.fontSize.value + 1.5f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textColor
                    )
                }

                trimmed.startsWith("## ") -> {
                    Text(
                        text = buildInlineMarkdown(trimmed.drop(3), accentColor, codeBackground),
                        style = baseStyle.copy(
                            fontSize = (baseStyle.fontSize.value + 3f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textColor
                    )
                }

                trimmed.startsWith("# ") -> {
                    Text(
                        text = buildInlineMarkdown(trimmed.drop(2), accentColor, codeBackground),
                        style = baseStyle.copy(
                            fontSize = (baseStyle.fontSize.value + 4.5f).sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = textColor
                    )
                }

                trimmed.startsWith("> ") -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(accentColor.copy(alpha = 0.75f), RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buildInlineMarkdown(trimmed.drop(2), accentColor, codeBackground),
                            style = baseStyle.copy(fontStyle = FontStyle.Italic),
                            color = textColor.copy(alpha = 0.88f)
                        )
                    }
                }

                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = baseStyle.copy(fontWeight = FontWeight.Bold),
                            color = accentColor,
                            modifier = Modifier.padding(end = 7.dp)
                        )
                        Text(
                            text = buildInlineMarkdown(trimmed.drop(2).trimStart(), accentColor, codeBackground),
                            style = baseStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                else -> {
                    val numberedMatch = Regex("^(\\d+\\.)\\s+(.*)$").find(trimmed)
                    if (numberedMatch != null) {
                        val num = numberedMatch.groupValues[1]
                        val body = numberedMatch.groupValues[2]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = num,
                                style = baseStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = accentColor,
                                modifier = Modifier.padding(end = 7.dp)
                            )
                            Text(
                                text = buildInlineMarkdown(body, accentColor, codeBackground),
                                style = baseStyle,
                                color = textColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = buildInlineMarkdown(trimmed, accentColor, codeBackground),
                            style = baseStyle,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownCodeBlockCard(
    language: String,
    code: String,
    accentColor: Color,
    onCopy: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1800L)
            justCopied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (c.isDark) Color(0xFF0A0F1A) else Color(0xFF141B29))
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = language.ifBlank { "código" }.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = accentColor
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(aes.chipShape())
                    .clickable(role = Role.Button) {
                        justCopied = true
                        onCopy()
                    }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = if (justCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = "Copiar bloque de código",
                    tint = Color(0xFFDDE6F5),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (justCopied) "Copiado" else "Copiar código",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFDDE6F5)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                text = code,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 18.sp
                ),
                color = Color(0xFFE9F0FF)
            )
        }
    }
}

@Composable
fun ChatMessageActionRow(
    content: String,
    accentColor: Color,
    isUser: Boolean,
    showRegenerate: Boolean = false,
    onRegenerate: (() -> Unit)? = null,
    onEditPrompt: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    Row(
        modifier = modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiniChatActionChip(
            icon = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
            label = if (copied) "Copiado" else "Copiar",
            tint = if (copied) accentColor else c.textSecondary,
            onClick = {
                copied = true
                copyPlainTextToClipboard(context, content, "Mensaje copiado")
            }
        )

        if (!isUser) {
            MiniChatActionChip(
                icon = Icons.Default.Share,
                label = "Compartir",
                tint = c.textSecondary,
                onClick = { sharePlainText(context, content) }
            )
            if (showRegenerate && onRegenerate != null) {
                MiniChatActionChip(
                    icon = Icons.Default.Refresh,
                    label = "Regenerar",
                    tint = accentColor,
                    onClick = onRegenerate
                )
            }
        } else if (onEditPrompt != null) {
            MiniChatActionChip(
                icon = Icons.Default.Edit,
                label = "Editar",
                tint = c.textSecondary,
                onClick = onEditPrompt
            )
        }
    }
}

@Composable
private fun MiniChatActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val aes = LocalOrbitAesthetic.current
    val c = aes.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(aes.chipShape())
            .background(c.surface.copy(alpha = 0.55f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = tint
        )
    }
}

fun copyPlainTextToClipboard(context: Context, text: String, toastMessage: String = "Copiado al portapapeles") {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ORBIT", text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}

fun sharePlainText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir respuesta"))
}

private fun splitMarkdownSegments(raw: String): List<MarkdownSegment> {
    val normalized = raw.replace("\r\n", "\n")
    val lines = normalized.split("\n")
    val segments = mutableListOf<MarkdownSegment>()
    val currentText = mutableListOf<String>()
    var inCode = false
    var codeLang = ""
    val codeBuffer = mutableListOf<String>()

    for (line in lines) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                if (currentText.isNotEmpty()) {
                    segments.add(MarkdownSegment.TextLines(currentText.toList()))
                    currentText.clear()
                }
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
                codeBuffer.clear()
            } else {
                segments.add(MarkdownSegment.CodeFence(codeLang, codeBuffer.joinToString("\n")))
                inCode = false
                codeLang = ""
                codeBuffer.clear()
            }
        } else if (inCode) {
            codeBuffer.add(line)
        } else {
            currentText.add(line)
        }
    }

    if (inCode && codeBuffer.isNotEmpty()) {
        segments.add(MarkdownSegment.CodeFence(codeLang, codeBuffer.joinToString("\n")))
    } else if (currentText.isNotEmpty()) {
        segments.add(MarkdownSegment.TextLines(currentText.toList()))
    }

    return segments
}

private val INLINE_TOKEN_REGEX = Regex(
    "(\\[([^\\]]+)\\]\\((https?://[^)]+)\\)|`([^`]+)`|\\*\\*([^*]+)\\*\\*|__([^_]+)__|\\*([^*]+)\\*)"
)

private fun buildInlineMarkdown(
    text: String,
    accentColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val linkLabel = match.groupValues[2]
        val linkUrl = match.groupValues[3]
        val inlineCode = match.groupValues[4]
        val boldStars = match.groupValues[5]
        val boldUnders = match.groupValues[6]
        val italicStars = match.groupValues[7]

        when {
            linkLabel.isNotEmpty() && linkUrl.isNotEmpty() -> {
                pushLink(
                    LinkAnnotation.Url(
                        url = linkUrl,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = accentColor,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    )
                )
                append(linkLabel)
                pop()
            }

            inlineCode.isNotEmpty() -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBg,
                        fontWeight = FontWeight.Medium
                    )
                )
                append(" $inlineCode ")
                pop()
            }

            boldStars.isNotEmpty() || boldUnders.isNotEmpty() -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(boldStars.ifEmpty { boldUnders })
                pop()
            }

            italicStars.isNotEmpty() -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(italicStars)
                pop()
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}
