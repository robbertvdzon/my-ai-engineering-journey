package nl.robbertvdzon.llm.image

interface ImageReport {
    // Controleert dat iedere tekening exact terugkomt uit haar getallen en print er een.
    fun printRoundTrip(drawings: List<Drawing>, exampleLabel: Int)

    // Print de aantallen per set en een paar originelen naast hun varianten.
    fun printDataset(dataset: ImageDataset, exampleLabels: List<Int>)
}
