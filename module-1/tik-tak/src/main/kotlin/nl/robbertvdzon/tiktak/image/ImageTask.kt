package nl.robbertvdzon.tiktak.image

// Een taak met tekeningen.
interface ImageTask {
    // C1: alleen de invoer controleren. Een model voor de tekeningen is er nog niet.
    fun checkDrawings(config: ImageTaskConfig)
}
