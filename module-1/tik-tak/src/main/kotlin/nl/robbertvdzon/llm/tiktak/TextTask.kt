package nl.robbertvdzon.llm.tiktak

// Een model een taak met woorden laten leren.
interface TextTask {
    fun trainAndReport(config: TextTaskConfig)
}
