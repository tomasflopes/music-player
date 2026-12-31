package dev.tomasflopes.musicplayer.core.tags

internal fun bytes(hex: String): ByteArray =
    hex
        .split(' ')
        .filter { it.isNotEmpty() }
        .map { it.toInt(radix = 16).toByte() }
        .toByteArray()
