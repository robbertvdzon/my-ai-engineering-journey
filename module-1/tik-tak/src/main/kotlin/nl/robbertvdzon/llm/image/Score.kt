package nl.robbertvdzon.llm.image

// Hoe goed een model het op een set voorbeelden doet.
data class Score(val loss: Double, val correct: Int, val total: Int)
