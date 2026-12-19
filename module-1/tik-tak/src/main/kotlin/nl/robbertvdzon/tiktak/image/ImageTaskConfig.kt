package nl.robbertvdzon.tiktak.image

// Een tekening van rijen met '#' (ingekleurd) en '.' (leeg), met het antwoord erbij.
data class Drawing(val label: Int, val rows: List<String>)

// Een taak met tekeningen die een model later moet leren herkennen.
data class ImageTaskConfig(
    val title: String,
    val width: Int,
    val height: Int,
    val drawings: List<Drawing>,
)
