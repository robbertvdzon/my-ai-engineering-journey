package nl.robbertvdzon.hkh.zoek.graph

data class EntityType(val id: String, val parentId: String?, val description: String)

// ENTITY: het object is een andere entiteit. VALUE: het object is een waarde zoals een datum, nummer of beroep.
enum class ObjectKind { ENTITY, VALUE }

data class RelationType(
    val id: String,
    val parentId: String?,
    val description: String,
    val objectKind: ObjectKind,
    // Het verwachte type van onderwerp en object (of hun ouder). Gebruikt om een onbekend type te raden.
    val domainType: String?,
    val rangeType: String?,
    // Hooguit één waarde per onderwerp: verschillende waarden zijn een tegenspraak.
    val functional: Boolean,
    // De relatie geldt een periode; een jaartal is dan het begin (of het einde bij "tot").
    val stateful: Boolean,
    // Gelijke waarden bij gelijknamige personen zijn een aanwijzing voor dezelfde persoon.
    val confirming: Boolean,
    // Mag worden gevolgd bij het zoeken naar verbonden entiteiten.
    val traversable: Boolean,
)

// Een patroon dat een naam of relatietekst aan een type koppelt. De volgorde van de lijst is de voorrang.
data class PatternRule(val typeId: String, val pattern: Regex)

// Een bekende locatie met de schrijfwijzen die erbij horen.
data class KnownLocation(val name: String, val variants: List<String>)

data class Ontology(
    val entityTypes: Map<String, EntityType>,
    val relationTypes: Map<String, RelationType>,
    val entityRules: List<PatternRule>,
    val relationRules: List<PatternRule>,
    val locations: List<KnownLocation>,
) {
    // Het type zelf en al zijn ouders, van specifiek naar algemeen.
    fun ancestors(typeId: String): List<String> = generateSequence(typeId) { entityTypes[it]?.parentId }.toList()

    fun isEntityType(typeId: String, ancestorId: String) = ancestorId in ancestors(typeId)

    // Het type zelf en alle typen eronder, voor zoeken op een groep zoals "alle locaties".
    fun entityTypeAndDescendants(typeId: String): Set<String> =
        entityTypes.keys.filter { isEntityType(it, typeId) }.toSet()

    fun relationAncestors(typeId: String): List<String> = generateSequence(typeId) { relationTypes[it]?.parentId }.toList()
}

interface OntologyLoader {
    fun load(): Ontology
}
