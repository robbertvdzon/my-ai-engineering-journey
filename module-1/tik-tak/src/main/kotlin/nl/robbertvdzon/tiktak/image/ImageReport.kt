package nl.robbertvdzon.tiktak.image

interface ImageReport {
    // Controleert dat iedere tekening exact terugkomt uit haar getallen en print er een.
    fun printRoundTrip(drawings: List<Drawing>, exampleLabel: Int)
}
