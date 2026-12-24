package nl.robbertvdzon.hkh.zoek.analysis.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisKey
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisMode
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisOutcome
import nl.robbertvdzon.hkh.zoek.analysis.AnalysisStore
import nl.robbertvdzon.hkh.zoek.analysis.DocumentAnalysisService
import java.security.MessageDigest

// Hergebruikt een opgeslagen analyse met dezelfde instellingen (model, prompt, aanpak) en dezelfde inhoud van het artikel.
// Alleen nieuwe of gewijzigde artikelen gaan naar het model. Mislukte analyses worden niet bewaard, zodat ze opnieuw worden geprobeerd.
class StoredDocumentAnalysisService(
    private val delegate: DocumentAnalysisService,
    private val store: AnalysisStore,
    private val provider: String,
    private val model: String,
    private val promptVersion: String,
    private val mode: AnalysisMode,
) : DocumentAnalysisService {

    override fun analyze(document: Document): AnalysisOutcome {
        val key = AnalysisKey(document.id, provider, model, promptVersion, mode)
        val hash = contentHash(document)
        store.find(key, hash)?.let { return it.copy(reused = true) }
        val outcome = delegate.analyze(document)
        if (outcome.usable) store.save(key, hash, outcome)
        return outcome
    }
}

internal fun contentHash(document: Document): String =
    MessageDigest.getInstance("SHA-256").digest(document.tekst.toByteArray()).joinToString("") { "%02x".format(it) }
