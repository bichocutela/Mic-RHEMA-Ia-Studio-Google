package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class NavigationPresentationTest {
    private fun tab(id: String, route: String?, title: String = id, order: Int = 0,
                    bottom: Boolean = false, visible: Boolean = true, privileged: Boolean = false) =
        AppTab(id = id, title = title, systemRoute = route, order = order,
            showInBottomBar = bottom, isVisible = visible, isPrivate = privileged)

    @Test fun supportsParameterizedAndChildDestinations() {
        val cases = mapOf(
            "services?id={id}" to "services",
            "prayer?request=42" to "prayer",
            "plans?theme={theme}&planId={planId}" to "plans",
            "admin?section={section}" to "admin",
            "content?type={type}&id={id}" to "content",
            "devocionais?id={id}" to "devocionais",
            "devotionals" to "devocionais",
            "bible?book=João" to "bible",
            "bible_reader?book={book}&verse={verse}" to "bible",
            "bible_compare?book={book}" to "bible",
            "ibr_lesson/c1/l2" to "ibr",
            "ibr_course/{courseId}" to "ibr",
            "discipulado_pdf/{pdfId}" to "discipulado",
            "team" to "equipe",
            "custom_tab/c123" to "custom_tab/c123"
        )
        cases.forEach { (route, expected) -> assertEquals(route, expected, NavigationPresentation.section(route)) }
        assertEquals("custom_tab/c123", NavigationPresentation.section("custom_tab/{id}", "c123"))
        assertNull(NavigationPresentation.section(null))
    }

    @Test fun preservesAdminOrderAndMovesOverflowToDrawerWithoutChangingConfiguration() {
        val tabs = (0..6).map { tab("custom$it", null, order = it, bottom = true, privileged = it == 5) }.reversed()
        val before = tabs.map { it.copy() }
        val visible = NavigationPresentation.visible(tabs, true)
        assertEquals(listOf("custom0", "custom1", "custom2", "custom3"), NavigationPresentation.bottom(visible).map { it.id })
        assertEquals(7, NavigationPresentation.configuredBottom(visible).size)
        assertEquals(tabs.map { it.id }.toSet(), NavigationPresentation.drawerGroups(visible).values.flatten().map { it.id }.toSet())
        assertEquals(before, tabs)
        assertTrue(NavigationPresentation.drawerGroups(visible).values.flatten().single { it.id == "custom5" }.isPrivate)
    }

    @Test fun quickAndGroupsCoverEveryVisibleTabExactlyOnce() {
        val tabs = listOf(
            tab("home", "home", order = 0, bottom = true),
            tab("bible_tab", "old-route", "Bíblia", 1),
            tab("services", "services", "Renamed cultos", 2, true),
            tab("prayer", "prayer", "Pedidos de Oração", 3, true),
            tab("devotional", "devocionais", order = 4),
            tab("team", "equipe", "Equipe renomeada", 5),
            tab("adm", "admin", "Área ADM", 6),
            tab("10", "donations", order = 7),
            tab("settings", "settings", order = 8),
            tab("hidden", null, visible = false)
        )
        val visible = NavigationPresentation.visible(tabs, false)
        val quick = NavigationPresentation.quick(visible)
        val groups = NavigationPresentation.drawerGroups(visible)
        assertEquals(listOf("bible_tab", "devotional", "services", "prayer"), quick.map { it.id })
        assertEquals(visible.size, quick.size + groups.values.sumOf { it.size })
        assertEquals(visible.map { it.id }.toSet(), (quick + groups.values.flatten()).map { it.id }.toSet())
        assertEquals(listOf("team"), groups.getValue("Comunidade").map { it.id })
        assertEquals(listOf("adm"), groups.getValue("Administração").map { it.id })
        assertTrue(NavigationPresentation.visible(tabs, true).any { it.id == "10" })
    }

    @Test fun handlesEmptyAndRenamedTabsWithoutInventingAccess() {
        assertTrue(NavigationPresentation.bottom(emptyList()).isEmpty())
        assertTrue(NavigationPresentation.quick(emptyList()).isEmpty())
        assertTrue(NavigationPresentation.drawerGroups(emptyList()).isEmpty())
        assertEquals("Oração", NavigationPresentation.bottomLabel(tab("6", "prayer", "Pedidos de Oração")))
        assertEquals("Intercessão", NavigationPresentation.bottomLabel(tab("6", "prayer", "Intercessão")))
        assertEquals("Cultos e eventos", NavigationPresentation.quickLabel(tab("2", "services", "Cultos")))
        assertEquals("custom_tab/abc", NavigationPresentation.route(tab("abc", null)))
    }
}
