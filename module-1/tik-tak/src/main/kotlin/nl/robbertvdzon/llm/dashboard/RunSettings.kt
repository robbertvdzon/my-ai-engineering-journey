package nl.robbertvdzon.llm.dashboard

// De instelbare waarden van een trainingsrun.
data class RunSettings(
    val learningRate: Double = 0.1,
    val batchSize: Int = 40,
    val epochs: Int = 200,
    val hiddenCount: Int = 16,
    val variantsPerDrawing: Int = 3, // hoeveelheid trainingsruis: aantal varianten per cijfer
    val maxChangedPixels: Int = 2,   // hoeveelheid trainingsruis: pixels per variant
    val trainingCount: Int = 5000,   // alleen MNIST: aantal trainingsbeelden
) {
    init {
        require(learningRate > 0.0 && learningRate <= 10.0) { "Leertempo moet boven 0 en hooguit 10 zijn" }
        require(batchSize in 1..1000) { "Batchgrootte moet 1 tot en met 1000 zijn" }
        require(epochs in 1..5000) { "Aantal epochs moet 1 tot en met 5000 zijn" }
        require(hiddenCount in 1..64) { "Verborgen neuronen moet 1 tot en met 64 zijn" }
        require(variantsPerDrawing in 0..10) { "Varianten per cijfer moet 0 tot en met 10 zijn" }
        require(maxChangedPixels in 1..5) { "Gewijzigde pixels moet 1 tot en met 5 zijn" }
        require(trainingCount in 1..59000) { "Aantal trainingsbeelden moet 1 tot en met 59000 zijn" }
    }
}
