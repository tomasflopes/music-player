package dev.tomasflopes.musicplayer.core.analysis.contract

interface ContractFixtures {
    fun location(name: String): String

    fun missingLocation(): String

    fun referenceText(): String
}

class ContractCheck(
    val name: String,
    val run: () -> Unit,
)
