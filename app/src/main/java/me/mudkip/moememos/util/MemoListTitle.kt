package me.mudkip.moememos.util

private val codeFence = Regex("""^\s*(```|~~~).*""")
private val ruleOrTableSeparator = Regex("""^[\s|:*_=-]+$""")
private val blockPrefix = Regex("""^\s*(?:>\s*|#{1,6}\s+|[-*+]\s+(?:\[[ xX]]\s+)?|\d+[.)]\s+)""")
private val imageOrLink = Regex("""!?\[([^\[\]]*)]\([^()]*\)""")
private val emphasis = Regex("""(\*\*|__|~~|`)(.+?)\1""")
private val italic = Regex("""(?<![\w*])([*_])(?=\S)(.+?)(?<=\S)\1(?![\w*])""")
private val onlyTags = Regex("""^(?:#[^\s#]+\s*)+$""")

/**
 * The first line of [content] worth showing as a title, without its Markdown markers, or null when
 * the memo has no text. A line holding nothing but tags is used only if there is no other text.
 */
fun memoListTitle(content: String): String? {
    var tagLine: String? = null
    for (line in content.lineSequence()) {
        if (codeFence.matches(line) || ruleOrTableSeparator.matches(line)) continue
        val text = plainText(line)
        if (text.isEmpty()) continue
        if (!onlyTags.matches(text)) return text
        if (tagLine == null) tagLine = text
    }
    return tagLine
}

private fun plainText(line: String): String {
    var text = line
    // Prefixes nest, as in "> - [ ] task".
    while (true) {
        val stripped = blockPrefix.replaceFirst(text, "")
        if (stripped == text) break
        text = stripped
    }
    return text
        .replace(imageOrLink, "$1")
        .replace(emphasis, "$2")
        .replace(italic, "$2")
        .let(::removeTextStyleTags)
        .trim()
}
