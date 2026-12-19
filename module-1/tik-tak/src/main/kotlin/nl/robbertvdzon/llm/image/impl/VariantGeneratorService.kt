package nl.robbertvdzon.llm.image.impl

import nl.robbertvdzon.llm.image.Drawing
import nl.robbertvdzon.llm.image.VariantGenerator
import kotlin.random.Random

// Een variant heeft een paar pixels die anders zijn dan in het origineel.
class VariantGeneratorService : VariantGenerator {

    override fun variants(
        originals: List<Drawing>,
        variantsPerDrawing: Int,
        maxChangedPixels: Int,
        seed: Int,
    ): List<Drawing> {
        // Een nieuwe Random per aanroep, zodat dezelfde seed dezelfde varianten geeft.
        val random = Random(seed)

        return originals.flatMap { original ->
            // distinct() slaat een variant over die al eerder gemaakt is.
            generateSequence { variant(original, maxChangedPixels, random) }.distinct().take(variantsPerDrawing).toList()
        }
    }

    // Begint altijd bij het origineel, zodat veranderingen zich niet opstapelen.
    private fun variant(original: Drawing, maxChangedPixels: Int, random: Random): Drawing {
        val width = original.rows.first().length
        val pixels = original.rows.joinToString("").toCharArray()

        val count = random.nextInt(1, maxChangedPixels + 1)
        pixels.indices.shuffled(random).take(count).forEach { index ->
            pixels[index] = if (pixels[index] == FILLED) EMPTY else FILLED
        }

        return Drawing(original.label, String(pixels).chunked(width))
    }
}
