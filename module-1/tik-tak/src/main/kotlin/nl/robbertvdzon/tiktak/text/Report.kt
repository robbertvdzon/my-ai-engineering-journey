package nl.robbertvdzon.tiktak.text

import nl.robbertvdzon.tiktak.Example
import nl.robbertvdzon.tiktak.model.Model

interface Report {
    // Print hoe goed het model op dit moment is.
    fun printScore(moment: String, model: Model, examples: List<Example>)
}
