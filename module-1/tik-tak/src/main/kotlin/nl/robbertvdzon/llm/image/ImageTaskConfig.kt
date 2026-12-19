package nl.robbertvdzon.llm.image

// Een tekening van rijen met '#' (ingekleurd) en '.' (leeg), met het antwoord erbij.
data class Drawing(val label: Int, val rows: List<String>)

// Een taak met tekeningen die een model later moet leren herkennen.
data class ImageTaskConfig(
    val title: String,
    val width: Int,
    val height: Int,
    val drawings: List<Drawing>,           // originelen om op te trainen
    val validationDrawings: List<Drawing>, // los getekend, om instellingen te kiezen
    val testDrawings: List<Drawing>,       // los getekend, voor de eindmeting
    val variantsPerDrawing: Int,           // alleen voor de trainingstekeningen
    val maxChangedPixels: Int,             // een variant verschilt 1 tot en met zoveel pixels
    val seed: Int,                         // zelfde seed, zelfde varianten
    val hiddenCount: Int,                  // verborgen neuronen in het model
    val classCount: Int,                   // aantal mogelijke antwoorden
    val modelSeed: Int,                    // zelfde seed, zelfde begingewichten
)
