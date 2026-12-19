package nl.robbertvdzon.tiktak

interface Report {
    // Print hoe goed het model op dit moment is.
    fun printScore(moment: String, model: Model, examples: List<Example>)
}
