package nl.robbertvdzon.hkh.zoek.graph.impl

// Herkent teksten die een waarde zijn (jaar, datum, bedrag, nummer) en geen entiteit met een naam.
object ValueShape {
    private val months = "januari|februari|maart|april|mei|juni|juli|augustus|september|oktober|november|december"
    private val patterns = listOf(
        Regex("^(in |tot |vanaf |sinds |rond |circa |ca\\.? |omstreeks |vóór |voor |na )?\\d{4}\\??$"),
        Regex("^\\d{1,2}[-/. ]\\d{1,2}[-/. ]\\d{2,4}$"),
        Regex("^(op |de )?\\d{1,2}(e|ste)? ($months)\\.?( \\d{4})?$", RegexOption.IGNORE_CASE),
        Regex("^($months) \\d{4}$", RegexOption.IGNORE_CASE),
        Regex("^(f|ƒ|€|\\$)?\\s?[\\d.,]+(\\s?(gulden|euro|m2|m²|ha|are|roeden))?$", RegexOption.IGNORE_CASE),
        Regex("^\\d{4}-\\d{3}[\\dxX]$"),
        Regex("^\\d{4}\\s?[-–]\\s?\\d{4}$"),
    )

    fun isValue(text: String): Boolean = text.trim().let { trimmed -> patterns.any { it.matches(trimmed) } }
}
