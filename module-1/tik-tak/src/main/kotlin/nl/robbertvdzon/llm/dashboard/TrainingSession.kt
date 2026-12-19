package nl.robbertvdzon.llm.dashboard

import nl.robbertvdzon.llm.common.VectorExample

// Een model met zijn training, dat gestart, gepauzeerd en bekeken kan worden.
interface TrainingSession {
    val width: Int
    val height: Int

    fun state(): SessionState

    // Een voorbeeld met zijn label, om in te laden en te bekijken.
    fun example(index: Int): VectorExample

    // Nieuw model met deze instellingen, en trainen.
    fun start(settings: RunSettings)

    // Stopt na de lopende epoch.
    fun pause()

    // Traint door met dezelfde gewichten.
    fun resume()

    // Nieuw model, lege grafieken.
    fun reset(settings: RunSettings)

    // Tien kansen voor een raster van pixels.
    fun predict(pixels: DoubleArray): DoubleArray

    // De invoergewichten van een verborgen neuron, in dezelfde volgorde als de pixels.
    fun inputWeights(neuron: Int): DoubleArray

    // De grootste gewichtswaarde van alle neuronen, voor een gelijke kleurschaal.
    fun largestInputWeight(): Double

    // Beide geven een melding met het resultaat van de controle terug.
    fun save(): String

    fun load(): String
}
