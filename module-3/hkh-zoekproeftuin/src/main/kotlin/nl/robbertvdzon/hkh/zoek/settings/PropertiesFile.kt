package nl.robbertvdzon.hkh.zoek.settings

import java.util.Properties

// Alleen om de resources van dit project te vinden: een JDK-klasse zoekt in de verkeerde classloader.
private object ResourceAnchor

// Leest een .properties-bestand uit de resources. Alle configuratie van de proeftuin loopt hierlangs.
fun loadProperties(resource: String): Properties {
    val properties = Properties()
    val stream = ResourceAnchor::class.java.getResourceAsStream(resource)
        ?: error("Configuratiebestand $resource niet gevonden")
    stream.use { properties.load(it) }
    return properties
}

// Een omgevingsvariabele gaat voor op het bestand, zodat een instelling te wisselen is zonder het bestand te wijzigen.
fun Properties.setting(key: String, environment: String? = null): String =
    environment?.let { System.getenv(it) } ?: getProperty(key) ?: error("Instelling '$key' ontbreekt")
