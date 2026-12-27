package com.example.apitool.markdown

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 代码语法高亮 VisualTransformation，按文件扩展名选择关键字集合并着色。
 */
class SyntaxHighlightTransformation(private val ext: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(syntaxHighlight(text.text, ext), OffsetMapping.Identity)
    }
}

/**
 * 对代码片段做简单语法高亮：关键字、字符串、注释、数字分别着色。
 */
fun syntaxHighlight(code: String, ext: String): AnnotatedString = buildAnnotatedString {
    val keywords = when (ext.lowercase()) {
        "kt", "kts" -> setOf("val", "var", "fun", "class", "object", "if", "else", "when", "for", "while", "do", "return", "import", "package", "private", "public", "protected", "internal", "abstract", "interface", "enum", "data", "sealed", "open", "override", "init", "constructor", "super", "this", "null", "true", "false", "try", "catch", "finally", "throw", "in", "is", "as", "typealias", "companion", "inline", "suspend", "tailrec", "operator", "infix")
        "java" -> setOf("public", "private", "protected", "class", "interface", "enum", "abstract", "final", "static", "void", "int", "long", "double", "float", "boolean", "char", "byte", "short", "String", "null", "true", "false", "if", "else", "for", "while", "do", "switch", "case", "break", "continue", "return", "new", "import", "package", "extends", "implements", "throws", "try", "catch", "finally", "throw", "super", "this", "synchronized", "volatile", "transient")
        "py" -> setOf("def", "class", "if", "elif", "else", "for", "while", "break", "continue", "return", "import", "from", "as", "try", "except", "finally", "raise", "with", "yield", "lambda", "pass", "in", "not", "and", "or", "is", "None", "True", "False", "async", "await", "self", "global", "nonlocal", "del", "assert")
        "js", "mjs", "ts" -> setOf("function", "const", "let", "var", "if", "else", "for", "while", "do", "return", "import", "export", "from", "as", "class", "extends", "new", "this", "null", "undefined", "true", "false", "try", "catch", "finally", "throw", "async", "await", "yield", "of", "in", "typeof", "instanceof", "switch", "case", "break", "continue", "default", "delete")
        "html", "htm", "xml" -> emptySet()
        "css" -> setOf("@import", "@media", "@keyframes", "@font-face", "!important")
        "sh", "bash", "zsh" -> setOf("if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case", "esac", "function", "return", "exit", "export", "local", "source", "in")
        else -> emptySet()
    }
    val comments = setOf("py", "sh", "bash", "zsh", "js", "mjs", "ts", "java", "kt", "kts")
    val hasLineComments = ext.lowercase() in comments
    val tokenRegex = Regex("""("[^"]*"|'[^']*'|[a-zA-Z_]\w*|\d+\.?\d*|//[^\n]*|#[^\n]*)""")
    var lastEnd = 0
    for (match in tokenRegex.findAll(code)) {
        append(code.substring(lastEnd, match.range.first))
        val token = match.value
        val isString = (token.startsWith('"') || token.startsWith('\'')) && token.length > 1
        val isComment = if (hasLineComments) token.startsWith("//") || token.startsWith("#") else token.startsWith("/*")
        val isNumber = token.first().isDigit()
        val isKeyword = token in keywords
        when {
            isComment -> withStyle(SpanStyle(color = Color(0xFF6A9955))) { append(token) }
            isString -> withStyle(SpanStyle(color = Color(0xFFCE9178))) { append(token) }
            isNumber -> withStyle(SpanStyle(color = Color(0xFFB5CEA8))) { append(token) }
            isKeyword -> withStyle(SpanStyle(color = Color(0xFF569CD6))) { append(token) }
            else -> append(token)
        }
        lastEnd = match.range.last + 1
    }
    append(code.substring(lastEnd))
}

/**
 * 解析行内 Markdown：**加粗**、*斜体*、`行内代码`。
 */
fun parseInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val regex = Regex("""\*\*(.+?)\*\*|\*(.+?)\*|`(.+?)`""")
    var lastEnd = 0
    for (match in regex.findAll(text)) {
        append(text.substring(lastEnd, match.range.first))
        when {
            match.groupValues[1].isNotEmpty() -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(match.groupValues[1])
                }
            }
            match.groupValues[2].isNotEmpty() -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(match.groupValues[2])
                }
            }
            match.groupValues[3].isNotEmpty() -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                    append(match.groupValues[3])
                }
            }
        }
        lastEnd = match.range.last + 1
    }
    append(text.substring(lastEnd))
}

/**
 * 解析标题层级（1..6），非标题返回 0。
 */
fun parseHeadingLevel(line: String): Int {
    val trimmed = line.trimStart()
    val level = trimmed.takeWhile { it == '#' }.length
    if (level in 1..6 && trimmed.length > level && trimmed[level] == ' ') return level
    return 0
}

/**
 * 渲染 Markdown 文本：标题、分割线、无序/有序列表与普通段落。
 */
@Composable
fun MarkdownContent(text: String, modifier: Modifier = Modifier) {
    val lines = text.split("\n")
    Column(modifier = modifier) {
        var first = true
        for (line in lines) {
            val trimmed = line.trim()
            val headingLevel = parseHeadingLevel(line)

            if (headingLevel > 0) {
                val headingText = line.trimStart().drop(headingLevel).trimStart()
                val size = when (headingLevel) {
                    1 -> 22.sp; 2 -> 20.sp; 3 -> 18.sp; 4 -> 16.sp; 5 -> 15.sp; else -> 14.sp
                }
                Text(
                    text = parseInlineMarkdown(headingText),
                    fontSize = size,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                first = false
            } else if (trimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                first = false
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                val itemText = parseInlineMarkdown(trimmed.substring(2))
                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                    Text("•  ", fontWeight = FontWeight.Bold)
                    Text(itemText)
                }
                first = false
            } else if (trimmed.matches(Regex("^\\d+\\.\\s.*"))) {
                val num = trimmed.takeWhile { it.isDigit() }
                val itemText = parseInlineMarkdown(trimmed.drop(num.length).trimStart().removePrefix(".").trimStart())
                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                    Text("$num.  ")
                    Text(itemText)
                }
                first = false
            } else if (trimmed.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                first = false
            } else {
                if (!first) {
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(parseInlineMarkdown(line))
                first = false
            }
        }
    }
}
