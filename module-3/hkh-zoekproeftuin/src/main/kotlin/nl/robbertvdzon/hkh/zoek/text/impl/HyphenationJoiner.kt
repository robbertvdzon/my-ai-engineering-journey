package nl.robbertvdzon.hkh.zoek.text.impl

import nl.robbertvdzon.hkh.zoek.text.TextNormalizer

// Een letter, een streepje, een regelovergang en weer een letter: "bak-\nkerij" wordt "bakkerij".
private val HYPHENATED = Regex("(\\p{L})-[ \\t]*\\R[ \\t]*(\\p{L})")

// Let op: dit weet niet of het streepje een afbreking was of bij het woord hoort ("Noord-\nHolland").
class HyphenationJoiner : TextNormalizer {
    override fun normalize(original: String) = original.replace(HYPHENATED, "$1$2")
}
