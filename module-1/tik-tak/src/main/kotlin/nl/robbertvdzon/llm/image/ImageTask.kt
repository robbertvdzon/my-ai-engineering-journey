package nl.robbertvdzon.llm.image

// Een taak met tekeningen.
interface ImageTask {
    // C1: alleen de invoer controleren. Een model voor de tekeningen is er nog niet.
    fun checkDrawings(config: ImageTaskConfig)

    // C2: maak de trainings-, validatie- en testset.
    fun prepareDataset(config: ImageTaskConfig)

    // C3: laat een ongetraind model een tekening voorspellen.
    fun forwardPass(config: ImageTaskConfig)

    // C4: controleer de hellingen en leer het model de originele tekeningen.
    fun learn(config: ImageTaskConfig)

    // C5: kies een leertempo op de validatieset en meet die versie op de testset.
    fun compareLearningRates(config: ImageTaskConfig)
}
