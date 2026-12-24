package nl.robbertvdzon.hkh.zoek.database

import java.util.Properties

data class DatabaseSettings(
    val url: String,
    val user: String,
    val password: String,
)

private const val CONFIG_FILE = "/zoekproeftuin.properties"

// De waarden staan in zoekproeftuin.properties; omgevingsvariabelen gaan voor.
fun loadDatabaseSettings(): DatabaseSettings {
    val properties = Properties()
    val stream = DatabaseSettings::class.java.getResourceAsStream(CONFIG_FILE)
        ?: error("Configuratiebestand $CONFIG_FILE niet gevonden")
    stream.use { properties.load(it) }

    fun setting(key: String, environment: String): String =
        System.getenv(environment) ?: properties.getProperty(key) ?: error("Instelling '$key' ontbreekt")

    return DatabaseSettings(
        url = setting("database.url", "ZOEK_DB_URL"),
        user = setting("database.user", "ZOEK_DB_USER"),
        password = setting("database.password", "ZOEK_DB_PASSWORD"),
    )
}
