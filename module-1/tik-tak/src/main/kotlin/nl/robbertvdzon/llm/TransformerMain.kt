package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.tokenizer.impl.TokenizerService
import nl.robbertvdzon.llm.tokenizer.impl.WindowBuilderService
import nl.robbertvdzon.llm.training.impl.TrainingService
import nl.robbertvdzon.llm.transformer.TransformerTask
import nl.robbertvdzon.llm.transformer.impl.CheckpointStoreService
import nl.robbertvdzon.llm.transformer.impl.TransformerFactoryService
import nl.robbertvdzon.llm.transformer.impl.TransformerTaskService
import nl.robbertvdzon.llm.transformer.impl.TransformerTrainingService
import nl.robbertvdzon.llm.transformer.tikTakTransformerConfig
import java.io.File

// Traint de Tik-Tak-transformer en bewaart een checkpoint.
fun main() {
    val transformers = TransformerFactoryService()

    val task: TransformerTask = TransformerTaskService(
        tokenizer = TokenizerService(tikTakTransformerConfig.vocabulary),
        windowBuilder = WindowBuilderService(),
        transformers = transformers,
        training = TransformerTrainingService(),
        models = ModelFactoryService(),
        oneTokenTraining = TrainingService(),
        store = CheckpointStoreService(File("saved-models/transformer.properties"), transformers),
    )
    task.run(tikTakTransformerConfig)
}
