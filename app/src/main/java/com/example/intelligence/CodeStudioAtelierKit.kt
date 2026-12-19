package com.example.intelligence

import com.example.atelier.AestheticPackage

internal const val ATELIER_CSS_PATH = "orbit/atelier.css"

internal fun atelierCss(aesthetic: AestheticPackage): String {
    val c = aesthetic.colors
    fun color(raw: String, fallback: String): String =
        raw.takeIf { it.matches(Regex("#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})")) } ?: fallback
    return """
        /* Orbit Atelier design tokens · version 1 */
        :root {
          --orbit-background: ${color(c.backgroundHex, "#101010")};
          --orbit-surface: ${color(c.surfaceHex, "#202020")};
          --orbit-primary: ${color(c.primaryHex, "#77aaff")};
          --orbit-on-primary: ${color(c.onPrimaryHex, "#000000")};
          --orbit-secondary: ${color(c.secondaryHex, "#b9b9b9")};
          --orbit-text: ${color(c.textPrimaryHex, "#ffffff")};
          --orbit-muted: ${color(c.textSecondaryHex, "#b9b9b9")};
          --orbit-border: ${color(c.borderHex, "#888888")};
          --orbit-radius: ${aesthetic.shapes.cardCornerDp.coerceIn(0, 64)}px;
        }
        .orbit-surface { background: var(--orbit-background); color: var(--orbit-text); }
        .orbit-card { background: var(--orbit-surface); color: var(--orbit-text); border: 1px solid var(--orbit-border); border-radius: var(--orbit-radius); padding: 1rem; }
        .orbit-button { background: var(--orbit-primary); color: var(--orbit-on-primary); border: 1px solid var(--orbit-border); border-radius: var(--orbit-radius); min-height: 44px; padding: 0.65rem 1rem; font: inherit; cursor: pointer; }
        .orbit-input { background: var(--orbit-surface); color: var(--orbit-text); border: 1px solid var(--orbit-border); border-radius: var(--orbit-radius); min-height: 44px; padding: 0.65rem; font: inherit; }
        .orbit-button:focus-visible, .orbit-input:focus-visible { outline: 3px solid var(--orbit-secondary); outline-offset: 2px; }
        .orbit-muted { color: var(--orbit-muted); }
    """.trimIndent()
}

internal fun linkAtelierCss(html: String): String {
    if (html.contains(ATELIER_CSS_PATH)) return html
    val link = "<link rel=\"stylesheet\" href=\"/$ATELIER_CSS_PATH\">"
    val close = Regex("(?i)</head\\s*>").find(html)
    if (close != null) return html.substring(0, close.range.first) + link + "\n" + html.substring(close.range.first)
    val root = Regex("(?is)<html(?:\\s[^>]*)?>").find(html) ?: error("HTML sin raíz.")
    return html.substring(0, root.range.last + 1) + "<head>$link</head>" + html.substring(root.range.last + 1)
}
