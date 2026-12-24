package nl.robbertvdzon.hkh.zoek.analysis

import nl.robbertvdzon.hkh.zoek.Document

// Laat een taalmodel een artikel analyseren tot een samenvatting, onderwerpen en feiten met bewijs.
interface DocumentAnalysisService {
    fun analyze(document: Document): AnalysisOutcome
}

// Eén aanroep voor alles, of een afzonderlijke aanroep per onderdeel (samenvatting, onderwerpen, feiten).
enum class AnalysisMode { COMBINED, SEPARATE }
