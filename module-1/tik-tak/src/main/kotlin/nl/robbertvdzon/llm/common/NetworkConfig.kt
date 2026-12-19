package nl.robbertvdzon.llm.common

// De afmetingen van een netwerk met een verborgen laag.
data class NetworkConfig(
    val inputCount: Int,  // aantal getallen als invoer
    val hiddenCount: Int, // aantal verborgen neuronen
    val outputCount: Int, // aantal mogelijke antwoorden
)
