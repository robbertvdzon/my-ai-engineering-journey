package nl.robbertvdzon.hkh.zoek.experiment

import nl.robbertvdzon.hkh.zoek.SearchEngine
import nl.robbertvdzon.hkh.zoek.benchmark.ReferenceQuestion

// Eén vraag, meerdere zoekvarianten die in precies één onderdeel van elkaar verschillen.
// `changes` zegt welk onderdeel dat is; de referentie ligt vast voordat de uitkomst bekend is.
data class Experiment(
    val title: String,
    val changes: String,
    val question: ReferenceQuestion,
    val engines: List<SearchEngine>,
)
