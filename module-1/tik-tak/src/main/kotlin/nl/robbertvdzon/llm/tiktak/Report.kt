package nl.robbertvdzon.llm.tiktak

import nl.robbertvdzon.llm.common.Example
import nl.robbertvdzon.llm.model.Model

interface Report {
    // Print hoe goed het model op dit moment is.
    fun printScore(moment: String, model: Model, examples: List<Example>)
}
