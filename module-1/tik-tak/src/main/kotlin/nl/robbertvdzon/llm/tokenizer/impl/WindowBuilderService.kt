package nl.robbertvdzon.llm.tokenizer.impl

import nl.robbertvdzon.llm.tokenizer.ContextWindow
import nl.robbertvdzon.llm.tokenizer.WindowBuilder

class WindowBuilderService : WindowBuilder {

    // Het venster schuift steeds een plek op; de doelen beginnen een positie later.
    override fun windows(tokenIds: List<Int>, contextLength: Int): List<ContextWindow> =
        (0 until tokenIds.size - contextLength).map { start ->
            ContextWindow(
                inputIds = tokenIds.subList(start, start + contextLength).toList(),
                targetIds = tokenIds.subList(start + 1, start + contextLength + 1).toList(),
            )
        }
}
