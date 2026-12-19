package nl.robbertvdzon.llm.dashboard

import nl.robbertvdzon.llm.model.TrainableNetwork

// Alles wat nodig is om een model later op dezelfde manier te gebruiken.
class SavedModel(
    val model: TrainableNetwork,
    val settings: RunSettings,
    val epoch: Int,
    val checkProbabilities: DoubleArray, // kansen voor de vaste controletekening bij het opslaan
)

interface ModelStore {
    val location: String

    fun save(saved: SavedModel)

    fun load(): SavedModel
}
