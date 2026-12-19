package nl.robbertvdzon.tiktak.text

// Een regel trainingsdata: na deze woorden hoort dit woord te komen.
data class TrainingRow(val inputs: List<String>, val expected: String)

// Een taak met woorden die een model moet leren.
data class TextTaskConfig(
    val title: String,
    val words: List<String>,     // de woorden die het model kent
    val rows: List<TrainingRow>, // iedere regel heeft evenveel invoerwoorden
    val embeddingWidth: Int,
    val seed: Int,               // zelfde seed, zelfde random begingewichten
)
