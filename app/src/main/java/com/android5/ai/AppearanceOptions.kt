package com.android5.ai

object AppearanceOptions {
    val materialThemes = listOf("dynamic", "light", "dark", "amoled", "midnight", "ocean", "forest", "sunset")
    val miuixThemes = listOf("miuix", "miuix_light", "miuix_dark")
    val themes = materialThemes + miuixThemes

    fun isMiuix(value: String): Boolean = value in miuixThemes

    fun isDark(value: String, systemDark: Boolean): Boolean = when (theme(value)) {
        "light", "sunset", "miuix_light" -> false
        "dark", "amoled", "midnight", "ocean", "forest", "miuix_dark" -> true
        else -> systemDark
    }
    val bubbles = listOf("outlined", "filled", "tonal", "classic")

    fun theme(value: String): String = when (value) {
        "old_android" -> "forest"
        "holo" -> "ocean"
        "compact" -> "dynamic"
        in themes -> value
        else -> "dynamic"
    }

    fun bubble(value: String): String = value.takeIf { it in bubbles } ?: "tonal"
}
