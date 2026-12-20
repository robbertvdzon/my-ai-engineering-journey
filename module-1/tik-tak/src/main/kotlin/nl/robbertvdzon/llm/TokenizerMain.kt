package nl.robbertvdzon.llm

import nl.robbertvdzon.llm.model.impl.ModelFactoryService
import nl.robbertvdzon.llm.tiktak.TrainingData
import nl.robbertvdzon.llm.tiktak.impl.TrainingDataService
import nl.robbertvdzon.llm.tiktak.tikTakConfig
import nl.robbertvdzon.llm.tokenizer.TokenizerTask
import nl.robbertvdzon.llm.tokenizer.ReferenceModel
import nl.robbertvdzon.llm.tokenizer.impl.TokenModelStoreService
import nl.robbertvdzon.llm.tokenizer.impl.TokenizerTaskService
import nl.robbertvdzon.llm.tokenizer.impl.WindowBuilderService
import nl.robbertvdzon.llm.tokenizer.tikTakTokenizerConfig
import nl.robbertvdzon.llm.training.impl.TrainingService
import java.io.File

// Tokenizer, contextvensters en de herlaadcontrole voor tik tak.
fun main() {
    val models = ModelFactoryService()
    val data: TrainingData = TrainingDataService(tikTakConfig.words, tikTakConfig.rows)

    val task: TokenizerTask = TokenizerTaskService(
        windowBuilder = WindowBuilderService(),
        models = models,
        training = TrainingService(),
        store = TokenModelStoreService(File("saved-models/tiktak.properties"), models),
        reference = ReferenceModel(data, tikTakConfig.embeddingWidth, tikTakConfig.seed),
    )
    task.run(tikTakTokenizerConfig)
}
