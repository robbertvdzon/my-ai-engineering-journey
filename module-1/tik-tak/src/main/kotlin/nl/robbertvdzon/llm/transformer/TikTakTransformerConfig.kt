package nl.robbertvdzon.llm.transformer

import nl.robbertvdzon.llm.tokenizer.tikTakTokenizerConfig

// Alles wat specifiek is voor tik tak.
val tikTakTransformerConfig = TransformerTaskConfig(
    vocabulary = tikTakTokenizerConfig.vocabulary,
    model = TransformerConfig(
        vocabularySize = tikTakTokenizerConfig.vocabulary.size,
        width = 8,
        hiddenWidth = 16,
        contextLimit = 8,
        seed = 42,
    ),
    pattern = listOf("tik", "tik", "tak", "tak"),
    trainingLengths = listOf(9, 10, 11, 13),
    validationLengths = listOf(12, 14),
    datasetVersion = "tiktak-patroon-v1",
    steps = 400,
    learningRate = 0.01,
)
