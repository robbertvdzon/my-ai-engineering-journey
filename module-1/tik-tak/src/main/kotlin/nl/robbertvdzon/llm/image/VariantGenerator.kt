package nl.robbertvdzon.llm.image

interface VariantGenerator {
    // Maakt van iedere tekening een aantal varianten met hetzelfde label.
    fun variants(originals: List<Drawing>, variantsPerDrawing: Int, maxChangedPixels: Int, seed: Int): List<Drawing>
}
