package nl.robbertvdzon.llm.common

// Dezelfde helling op twee manieren: gemeten met proefstappen en berekend met backpropagation.
data class SlopeComparison(val name: String, val measured: Double, val calculated: Double)
