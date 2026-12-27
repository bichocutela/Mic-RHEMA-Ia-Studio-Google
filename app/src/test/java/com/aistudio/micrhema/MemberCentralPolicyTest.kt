package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class MemberCentralPolicyTest {
    @Test fun accountOrIbrDoesNotGrantChurchAccess() {
        assertFalse(MemberCentralPolicy.canRead(true, false))
        assertFalse(MemberCentralPolicy.canRead(false, true))
        assertTrue(MemberCentralPolicy.canRead(true, true))
    }
    @Test fun draftsAndFuturePostsStayHidden() {
        assertFalse(MemberCentralPolicy.visible(CentralPost(published = false, publishAt = 1), 2))
        assertFalse(MemberCentralPolicy.visible(CentralPost(published = true, publishAt = 3), 2))
        assertTrue(MemberCentralPolicy.visible(CentralPost(published = true, publishAt = 2), 2))
    }
    @Test fun invalidDatesAndLinksAreRejected() {
        assertNull(MemberCentralPolicy.parseDate("31/02/2027 12:00"))
        assertNull(MemberCentralPolicy.parseDate("01/01/2027 25:00"))
        assertNotNull(MemberCentralPolicy.parseDate("01/01/2027 12:00"))
        assertFalse(MemberCentralPolicy.validLink("javascript:alert(1)"))
        assertFalse(MemberCentralPolicy.validLink("http://example.org"))
        assertFalse(MemberCentralPolicy.validLink("https://user@example.org"))
        assertTrue(MemberCentralPolicy.validLink("https://example.org/material"))
    }
    @Test fun categoriesAndHighlightsUseStableOrder() {
        val a = CentralPost(id = "a", category = CentralCategory.AGENDA, publishAt = 2, highlight = false)
        val b = CentralPost(id = "b", category = CentralCategory.AGENDA, publishAt = 1, highlight = true)
        val c = CentralPost(id = "c", category = CentralCategory.PASTORAL, publishAt = 3, highlight = true)
        assertEquals(listOf("b", "a"), MemberCentralPolicy.ordered(listOf(a,b,c), CentralCategory.AGENDA).map { it.id })
    }
}
