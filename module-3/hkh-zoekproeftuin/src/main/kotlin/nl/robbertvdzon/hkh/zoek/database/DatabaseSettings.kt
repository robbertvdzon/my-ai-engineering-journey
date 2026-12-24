package nl.robbertvdzon.hkh.zoek.database

import nl.robbertvdzon.hkh.zoek.settings.loadProperties
import nl.robbertvdzon.hkh.zoek.settings.setting

data class DatabaseSettings(
    val url: String,
    val user: String,
    val password: String,
)

// De waarden staan in zoekproeftuin.properties; omgevingsvariabelen gaan voor.
fun loadDatabaseSettings(): DatabaseSettings {
    val properties = loadProperties("/zoekproeftuin.properties")
    return DatabaseSettings(
        url = properties.setting("database.url", "ZOEK_DB_URL"),
        user = properties.setting("database.user", "ZOEK_DB_USER"),
        password = properties.setting("database.password", "ZOEK_DB_PASSWORD"),
    )
}
