package nl.robbertvdzon.tiktak.text

// Een model een taak met woorden laten leren.
interface TextTask {
    fun trainAndReport(config: TextTaskConfig)
}
