package nl.robbertvdzon.hkh.zoek.index.impl

private val SAFE_NAME = Regex("[a-z][a-z0-9_]*")

// Schema- en configuratienamen komen in SQL te staan zonder parameter. Daarom alleen veilige namen toelaten.
fun requireSafeName(name: String): String {
    require(SAFE_NAME.matches(name)) { "Ongeldige naam voor SQL: '$name'" }
    return name
}
