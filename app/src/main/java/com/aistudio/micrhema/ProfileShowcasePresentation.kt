package com.aistudio.micrhema

/** Presentation only: null draft means unchanged, empty string explicitly removes an item. */
internal enum class ProfileShowcaseKind(val label: String, val noneLabel: String, val storeKind: String) {
    DISTINCTIVE("Distintivos", "Sem distintivo", "distintivo"),
    FRAME("Molduras", "Sem moldura", "moldura"),
    EFFECT("Efeitos", "Sem efeito", "efeito")
}

internal data class ProfileShowcaseSelections(
    val distinctive: String? = null,
    val frame: String? = null,
    val effect: String? = null
) {
    operator fun get(kind: ProfileShowcaseKind): String? = when (kind) {
        ProfileShowcaseKind.DISTINCTIVE -> distinctive
        ProfileShowcaseKind.FRAME -> frame
        ProfileShowcaseKind.EFFECT -> effect
    }
}
internal data class ProfileShowcaseChange(val kind: ProfileShowcaseKind, val id: String)

internal fun profileShowcaseChanges(
    draft: ProfileShowcaseSelections,
    saved: ProfileShowcaseSelections
): List<ProfileShowcaseChange> = ProfileShowcaseKind.entries.mapNotNull { kind ->
    val value = draft[kind]
    if (value == null || value == saved[kind].orEmpty()) null else ProfileShowcaseChange(kind, value)
}

/** Never compress names into clipped tiles when the user has enlarged system text. */
internal fun profileShowcaseColumns(availableWidthDp: Float, fontScale: Float): Int {
    val minCardWidth = 132f * fontScale.coerceAtLeast(1f)
    return ((availableWidthDp + 8f) / (minCardWidth + 8f)).toInt().coerceIn(1, 3)
}
