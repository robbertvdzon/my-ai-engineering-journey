package nl.robbertvdzon.hkh.zoek.archive

import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion

// Leest referentievragen met hun vereiste bronnen uit een bestand naast de bronbestanden.
interface ReferenceQuestionLoader {
    fun load(): List<ReferenceQuestion>
}
