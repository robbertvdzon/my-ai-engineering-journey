package nl.robbertvdzon.llm.mnist.impl

import nl.robbertvdzon.llm.common.VectorExample
import nl.robbertvdzon.llm.mnist.MNIST_SIZE
import nl.robbertvdzon.llm.mnist.MnistData
import nl.robbertvdzon.llm.mnist.MnistSplit
import java.io.DataInputStream
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.random.Random

// Nummers aan het begin van een bestand die zeggen wat erin staat.
private const val IMAGE_FILE = 2051
private const val LABEL_FILE = 2049

private const val VALIDATION_COUNT = 1000

class MnistDataService(private val directory: File) : MnistData {

    private val trainingFiles by lazy { read("train-images-idx3-ubyte.gz", "train-labels-idx1-ubyte.gz") }
    private val testFiles by lazy { read("t10k-images-idx3-ubyte.gz", "t10k-labels-idx1-ubyte.gz") }

    override fun split(trainingCount: Int, seed: Int): MnistSplit {
        require(trainingCount in 1..trainingFiles.size - VALIDATION_COUNT) {
            "Aantal trainingsbeelden moet 1 tot en met ${trainingFiles.size - VALIDATION_COUNT} zijn"
        }
        val shuffled = trainingFiles.shuffled(Random(seed))

        // Validatie komt van het einde, zodat ze gelijk blijft bij meer of minder trainingsbeelden.
        return MnistSplit(shuffled.take(trainingCount), shuffled.takeLast(VALIDATION_COUNT))
    }

    override fun test(): List<VectorExample> = testFiles

    private fun read(imageName: String, labelName: String): List<VectorExample> =
        open(imageName).use { images ->
            open(labelName).use { labels ->
                check(images.readInt() == IMAGE_FILE) { "$imageName is geen beeldbestand" }
                check(labels.readInt() == LABEL_FILE) { "$labelName is geen labelbestand" }

                val count = images.readInt()
                check(labels.readInt() == count) { "Aantal beelden en labels is niet gelijk" }
                check(images.readInt() == MNIST_SIZE && images.readInt() == MNIST_SIZE) { "Andere beeldgrootte" }

                // Beeld en label staan in beide bestanden op dezelfde positie.
                val pixels = ByteArray(MNIST_SIZE * MNIST_SIZE)
                List(count) {
                    images.readFully(pixels)
                    // Een byte is in Kotlin -128..127; and 0xFF maakt er weer 0..255 van.
                    val values = DoubleArray(pixels.size) { index -> (pixels[index].toInt() and 0xFF) / 255.0 }
                    VectorExample(values, labels.readUnsignedByte())
                }
            }
        }

    private fun open(name: String): DataInputStream {
        val file = File(directory, name)
        require(file.exists()) { "MNIST-bestand ontbreekt: ${file.path}" }
        return DataInputStream(GZIPInputStream(file.inputStream()).buffered())
    }
}
