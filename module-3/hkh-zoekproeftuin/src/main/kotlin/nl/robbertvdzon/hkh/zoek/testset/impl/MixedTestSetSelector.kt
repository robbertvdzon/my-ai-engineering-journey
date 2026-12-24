package nl.robbertvdzon.hkh.zoek.testset.impl

import nl.robbertvdzon.hkh.zoek.Document
import nl.robbertvdzon.hkh.zoek.testset.TestSet
import nl.robbertvdzon.hkh.zoek.testset.TestSetSelector
import java.security.MessageDigest

private val UNCERTAIN = Regex("""vermoedelijk|waarschijnlijk|circa|\bca\.|omstreeks|rond (het jaar )?\d{4}|\b\d{4}\?""", RegexOption.IGNORE_CASE)

// Vijf soorten bronmateriaal, elk met een eigen filter, in deze volgorde (een document telt maar één keer).
// Binnen een soort bepaalt een hash van het document-ID de volgorde: willekeurig verdeeld, maar altijd hetzelfde.
class MixedTestSetSelector(private val perCategory: Int = 20) : TestSetSelector {

    private class Category(val name: String, val parts: List<Pair<(Document) -> Boolean, Int>>)

    private val categories = listOf(
        Category("korte fotobeschrijving", listOf(({ d: Document -> collection(d) == "beeldbank" && words(d) in 15..60 }) to perCategory)),
        Category("lang historisch artikel", listOf(({ d: Document -> collection(d) == "artikelen" && words(d) >= 100 }) to perCategory)),
        Category(
            "persoonsbeschrijving",
            listOf(
                ({ d: Document -> collection(d) == "bidprent" && words(d) >= 8 }) to perCategory * 2 / 5,
                ({ d: Document -> collection(d) == "objecten" && "Geboortedatum" in d.tekst }) to perCategory * 3 / 10,
                ({ d: Document -> collection(d) == "beeldbank" && "Personen en families" in d.tekst && words(d) >= 20 }) to 8,
            ),
        ),
        Category(
            "meerdere onderwerpen",
            listOf(
                ({ d: Document -> collection(d) == "transcripties" && words(d) >= 150 }) to perCategory / 2,
                ({ d: Document -> collection(d) == "objecten" && Regex("""\bart:""").findAll(d.tekst).count() >= 3 }) to perCategory - perCategory / 2,
            ),
        ),
        Category("onzekere jaartallen of gebeurtenissen", listOf(({ d: Document -> words(d) >= 30 && UNCERTAIN.containsMatchIn(d.tekst) }) to perCategory)),
    )

    override fun select(archive: List<Document>): TestSet {
        val taken = mutableSetOf<String>()
        val result = linkedMapOf<String, List<Document>>()
        categories.forEach { category ->
            val chosen = category.parts.flatMap { (filter, count) ->
                archive.filter { it.id !in taken && filter(it) }.sortedBy { hash(it.id) }.take(count).also { part -> taken += part.map { it.id } }
            }
            result[category.name] = chosen
        }
        return TestSet(result)
    }

    private fun collection(document: Document) = document.id.substringBefore('/')
    private fun words(document: Document) = document.tekst.split(Regex("\\s+")).size
    private fun hash(id: String) = MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString("") { "%02x".format(it) }
}
