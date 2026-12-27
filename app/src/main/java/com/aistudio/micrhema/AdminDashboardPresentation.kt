package com.aistudio.micrhema

/** Local shortcut layout only. No permission or backend settings are changed. */
internal object AdminDashboardPresentation {
    const val MAX_PINNED = 4
    val available = listOf("prayers", "members", "devotional", "banners", "news", "media",
        "services", "ibr", "xp", "redemptions", "profiles", "settings")
    val defaults = listOf("prayers", "members", "devotional", "banners")

    fun normalize(saved: List<String>): List<String> {
        val valid = saved.filter { it in available }.distinct()
        return (valid + defaults + available).distinct().take(MAX_PINNED)
    }

    fun remaining(pinned: List<String>): List<String> = available.filterNot { it in normalize(pinned) }

    fun toggle(draft: List<String>, id: String): List<String> =
        when {
            id !in available -> draft
            id in draft -> draft.filterNot { it == id }
            draft.size >= MAX_PINNED -> draft
            else -> draft + id
        }
}
