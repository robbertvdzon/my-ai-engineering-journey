package nl.robbertvdzon.hkh.zoek.representation

import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysis

// Maakt van een analyse de teksten die een vector krijgen: één voor de samenvatting, één per onderwerp, één per feit.
// Een leeg resultaat betekent dat er niets te embedden valt (bijvoorbeeld een artikel zonder feiten).
interface RepresentationBuilder {
    fun build(representation: Representation, analysis: DocumentAnalysis): List<String>
}
