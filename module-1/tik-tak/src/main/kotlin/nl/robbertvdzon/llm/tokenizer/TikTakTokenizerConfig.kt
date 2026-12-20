package nl.robbertvdzon.llm.tokenizer

// De afspraken voor tik tak. De volgorde van de woordenschat bepaalt de ID's.
val tikTakTokenizerConfig = TokenizerConfig(
    vocabulary = listOf("tik", "tak", BEGIN_TOKEN, END_TOKEN, UNKNOWN_TOKEN),
    contextLength = 3,
    exampleTexts = listOf("tik tak tik", "tik tok tak"),
    trainingTexts = listOf("tik tak tik", "tik tik tak tak", "tak tik tik"),
    validationTexts = listOf("tak tak tik", "tik tik tak"),
)
