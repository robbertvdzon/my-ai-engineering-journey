package nl.robbertvdzon.hkh.zoek.index

import nl.robbertvdzon.hkh.zoek.text.TextNormalizer

// Hoe een zoekindex is opgebouwd. Elk experiment krijgt een eigen schema, zodat varianten naast elkaar bestaan
// en er per experiment maar één onderdeel verschilt.
data class SearchIndexSettings(
    val schema: String,
    val textSearchConfig: String,
    val normalizer: TextNormalizer,
)
