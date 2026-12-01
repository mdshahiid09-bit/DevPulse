package com.devpulse.core.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

enum class CodeLanguage {
    KOTLIN, JAVA, XML_HTML, JSON, YAML, CSS, JS_TS, MARKDOWN, GRADLE, PROPERTIES, SHELL, PYTHON, PLAIN;

    companion object {
        fun fromPath(path: String): CodeLanguage {
            val ext = path.substringAfterLast('.', "").lowercase()
            val name = path.substringAfterLast('/').lowercase()
            return when {
                name == "gradlew" || ext in setOf("sh", "bash", "zsh") -> SHELL
                name.endsWith(".gradle") || name.endsWith(".gradle.kts") -> GRADLE
                ext in setOf("kt", "kts") -> KOTLIN
                ext == "java" -> JAVA
                ext in setOf("xml", "html", "htm", "svg") -> XML_HTML
                ext == "json" -> JSON
                ext in setOf("yml", "yaml") -> YAML
                ext == "css" -> CSS
                ext in setOf("js", "jsx", "ts", "tsx", "mjs") -> JS_TS
                ext in setOf("md", "markdown") -> MARKDOWN
                ext in setOf("properties", "toml", "ini", "pro") -> PROPERTIES
                ext == "py" -> PYTHON
                else -> PLAIN
            }
        }

        fun isBinaryOrUnsupported(path: String): Boolean {
            val ext = path.substringAfterLast('.', "").lowercase()
            return ext in setOf(
                "png", "jpg", "jpeg", "gif", "webp", "ico", "jar", "aar", "apk", "aab",
                "zip", "tar", "gz", "so", "dex", "class", "keystore", "jks", "p12", "pdf", "ttf", "otf", "woff"
            )
        }
    }
}

object SyntaxHighlighter {

    private val kotlinJavaKeywords = Regex(
        "\\b(package|import|class|interface|object|enum|sealed|data|abstract|open|override|fun|val|var|const|lateinit|suspend|inline|return|if|else|when|for|while|do|try|catch|finally|throw|is|in|as|true|false|null|public|private|protected|internal|companion|by|init|this|super|void|static|final|new|extends|implements|throws)\\b"
    )
    private val jsTsKeywords = Regex(
        "\\b(import|export|from|default|const|let|var|function|async|await|return|if|else|switch|case|for|while|try|catch|throw|class|extends|interface|type|enum|true|false|null|undefined|new|this)\\b"
    )
    private val pythonKeywords = Regex(
        "\\b(def|class|import|from|as|return|if|elif|else|for|while|try|except|finally|raise|with|async|await|yield|pass|break|continue|True|False|None|and|or|not|in|is|lambda)\\b"
    )
    private val shellKeywords = Regex(
        "\\b(if|then|else|elif|fi|for|do|done|while|case|esac|function|return|export|local|echo|exit|set|cd|chmod|mkdir|rm|cp|mv)\\b"
    )
    private val gradleKeywords = Regex(
        "\\b(plugins|dependencies|android|defaultConfig|buildTypes|signingConfigs|implementation|testImplementation|debugImplementation|ksp|alias|project|kotlin|java|apply|repositories|allprojects|subprojects|tasks|val|var|fun|if|else|true|false)\\b"
    )

    private val stringRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
    private val numberRegex = Regex("\\b\\d+(\\.\\d+)?[fFlL]?\\b")
    private val annotationRegex = Regex("@[A-Za-z_][A-Za-z0-9_]*")
    private val cCommentRegex = Regex("//.*|/\\*[\\s\\S]*?\\*/", RegexOption.MULTILINE)
    private val hashCommentRegex = Regex("#.*", RegexOption.MULTILINE)
    private val xmlTagRegex = Regex("</?[A-Za-z0-9_:-]+|/?>")
    private val xmlCommentRegex = Regex("<!--[\\s\\S]*?-->")
    private val yamlKeyRegex = Regex("^\\s*[A-Za-z0-9_.-]+(?=\\s*:)", RegexOption.MULTILINE)
    private val mdHeadingRegex = Regex("^#{1,6}\\s+.*$", RegexOption.MULTILINE)

    fun highlight(text: String, language: CodeLanguage, isDark: Boolean): AnnotatedString {
        if (language == CodeLanguage.PLAIN || text.length > 150_000) {
            return AnnotatedString(text)
        }
        val keywordColor = if (isDark) Color(0xFFC792EA) else Color(0xFF7B1FA2)
        val stringColor = if (isDark) Color(0xFFC3E88D) else Color(0xFF2E7D32)
        val commentColor = if (isDark) Color(0xFF697098) else Color(0xFF757575)
        val numberColor = if (isDark) Color(0xFFF78C6C) else Color(0xFFD84315)
        val tagColor = if (isDark) Color(0xFF82AAFF) else Color(0xFF1565C0)
        val annotationColor = if (isDark) Color(0xFFFFCB6B) else Color(0xFFEF6C00)

        val builder = AnnotatedString.Builder(text)

        fun applyMatches(regex: Regex, style: SpanStyle) {
            regex.findAll(text).forEach { m ->
                builder.addStyle(style, m.range.first, m.range.last + 1)
            }
        }

        when (language) {
            CodeLanguage.KOTLIN, CodeLanguage.JAVA -> {
                applyMatches(kotlinJavaKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                applyMatches(annotationRegex, SpanStyle(color = annotationColor))
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(cCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.GRADLE -> {
                applyMatches(gradleKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(cCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.JS_TS -> {
                applyMatches(jsTsKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(cCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.PYTHON -> {
                applyMatches(pythonKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                applyMatches(annotationRegex, SpanStyle(color = annotationColor))
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(hashCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.SHELL -> {
                applyMatches(shellKeywords, SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(hashCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.XML_HTML -> {
                applyMatches(xmlTagRegex, SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(xmlCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.JSON -> {
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(Regex("\\b(true|false|null)\\b"), SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
            }
            CodeLanguage.YAML -> {
                applyMatches(yamlKeyRegex, SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold))
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(Regex("\\b(true|false|null)\\b"), SpanStyle(color = keywordColor))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(hashCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.PROPERTIES -> {
                applyMatches(yamlKeyRegex, SpanStyle(color = tagColor))
                applyMatches(Regex("^[^=#\\n]+(?==)", RegexOption.MULTILINE), SpanStyle(color = tagColor, fontWeight = FontWeight.Medium))
                applyMatches(hashCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.CSS -> {
                applyMatches(Regex("\\b[a-z-]+(?=\\s*:)"), SpanStyle(color = tagColor))
                applyMatches(numberRegex, SpanStyle(color = numberColor))
                applyMatches(stringRegex, SpanStyle(color = stringColor))
                applyMatches(cCommentRegex, SpanStyle(color = commentColor, fontStyle = FontStyle.Italic))
            }
            CodeLanguage.MARKDOWN -> {
                applyMatches(mdHeadingRegex, SpanStyle(color = tagColor, fontWeight = FontWeight.Bold))
                applyMatches(Regex("`[^`]+`"), SpanStyle(color = stringColor))
            }
            CodeLanguage.PLAIN -> Unit
        }
        return builder.toAnnotatedString()
    }
}

class SyntaxHighlightVisualTransformation(
    private val filePath: String,
    private val isDark: Boolean
) : VisualTransformation {
    private val language = CodeLanguage.fromPath(filePath)

    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = SyntaxHighlighter.highlight(text.text, language, isDark)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
