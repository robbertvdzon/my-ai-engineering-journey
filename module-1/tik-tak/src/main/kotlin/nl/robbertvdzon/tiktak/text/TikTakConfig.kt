package nl.robbertvdzon.tiktak.text

// Alles wat specifiek is voor tik tak staat hier.
val tikTakConfig = TextTaskConfig(
    title = "Trainen in rondes (klein model, twee tokens context)",
    words = listOf("tik", "tak"),
    rows = listOf(
        TrainingRow(inputs = listOf("tik", "tik"), expected = "tak"),
        TrainingRow(inputs = listOf("tik", "tak"), expected = "tak"),
        TrainingRow(inputs = listOf("tak", "tik"), expected = "tik"),
        TrainingRow(inputs = listOf("tak", "tak"), expected = "tik"),
    ),
    embeddingWidth = 2,
    seed = 42,
)
