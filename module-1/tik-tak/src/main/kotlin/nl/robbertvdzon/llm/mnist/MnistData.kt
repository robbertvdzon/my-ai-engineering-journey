package nl.robbertvdzon.llm.mnist

import nl.robbertvdzon.llm.common.VectorExample

const val MNIST_SIZE = 28
const val MNIST_CLASSES = 10

// Training en validatie komen allebei uit de MNIST-trainingsbestanden.
class MnistSplit(val training: List<VectorExample>, val validation: List<VectorExample>)

// De MNIST-beelden: 784 pixelwaarden tussen 0.0 en 1.0, rij voor rij, met hun label.
interface MnistData {
    // Kiest met een vaste seed trainingsbeelden, en aparte validatiebeelden.
    fun split(trainingCount: Int, seed: Int): MnistSplit

    // De aparte testset.
    fun test(): List<VectorExample>
}
