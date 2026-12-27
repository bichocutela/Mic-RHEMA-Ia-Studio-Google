package com.aistudio.micrhema

/** Presentation only: never writes to app_tabs or changes access permissions. */
internal object NavigationPresentation {
    const val MAX_BOTTOM_TABS = 4
    const val CONTENT_GROUP = "CONTEÚDO"
    val groups = listOf(CONTENT_GROUP, "Comunidade", "Igreja", "Sistema", "Administração")

    fun route(tab: AppTab): String =
        if (tab.id == "bible_tab") "bible" else tab.systemRoute ?: "custom_tab/${tab.id}"

    /** Used for display/selection, not for actual navigation or deep-link arguments. */
    fun section(destination: String?, customId: String? = null): String? {
        val base = destination?.substringBefore('?') ?: return null
        return when {
            base == "custom_tab/{id}" && !customId.isNullOrBlank() -> "custom_tab/$customId"
            base in setOf("bible_reader", "bible_compare") -> "bible"
            base in setOf("devotionals", "devocionais") -> "devocionais"
            base == "team" -> "equipe"
            base.startsWith("ibr_course/") || base.startsWith("ibr_lesson/") -> "ibr"
            base.startsWith("discipulado_pdf/") -> "discipulado"
            else -> base
        }
    }

    fun visible(tabs: List<AppTab>, showDonations: Boolean): List<AppTab> =
        tabs.filter { it.isVisible && (it.id != "10" || showDonations) }.sortedBy { it.order }

    fun configuredBottom(visible: List<AppTab>): List<AppTab> =
        visible.filter { it.showInBottomBar }

    fun bottom(visible: List<AppTab>): List<AppTab> =
        configuredBottom(visible).take(MAX_BOTTOM_TABS)

    fun quick(visible: List<AppTab>): List<AppTab> =
        listOf("bible", "devocionais", "services", "prayer").mapNotNull { target ->
            visible.firstOrNull { route(it) == target }
        }

    fun drawerGroups(visible: List<AppTab>): Map<String, List<AppTab>> {
        val quickIds = quick(visible).map { it.id }.toSet()
        val grouped = visible.filterNot { it.id in quickIds }.groupBy { group(it) }
        return groups.mapNotNull { group -> grouped[group]?.let { group to it } }.toMap()
    }

    fun group(tab: AppTab): String = when (route(tab)) {
        "prayer", "members", "equipe" -> "Comunidade"
        "services", "donations" -> "Igreja"
        "settings", "about" -> "Sistema"
        "admin" -> "Administração"
        else -> CONTENT_GROUP
    }

    // Keep custom ADM labels; use short, recognizable text only for known original names.
    fun bottomLabel(tab: AppTab): String =
        if (route(tab) == "prayer" && tab.title.equals("Pedidos de Oração", ignoreCase = true)) "Oração"
        else tab.title

    fun quickLabel(tab: AppTab): String = when {
        route(tab) == "services" && tab.title == "Cultos" -> "Cultos e eventos"
        else -> tab.title
    }
}
