package nl.robbertvdzon.hkh.zoek.cli

import nl.robbertvdzon.hkh.zoek.rag.RagResult

interface RagResultFormatter {
    fun format(result: RagResult): String
}
