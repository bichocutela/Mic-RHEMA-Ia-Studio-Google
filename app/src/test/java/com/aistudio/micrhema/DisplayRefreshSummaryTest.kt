package com.aistudio.micrhema

import org.junit.Assert.*
import org.junit.Test

class DisplayRefreshSummaryTest {
    @Test fun standardPanelStays60() {
        assertEquals(DisplayRefreshSummary(60, listOf(60)), DisplayRefreshSummary.from(59.94f, listOf(59.94f, 60f)))
    }
    @Test fun adaptive90And120AreReportedNotForced() {
        assertEquals(DisplayRefreshSummary(90, listOf(60,90,120)), DisplayRefreshSummary.from(90f, listOf(120f,60f,90f)))
        assertEquals(DisplayRefreshSummary(120, listOf(60,120)), DisplayRefreshSummary.from(119.88f, listOf(60f,120f)))
        assertEquals(DisplayRefreshSummary(60, listOf(60,90,120)), DisplayRefreshSummary.from(60f, listOf(60f,90f,120f)))
    }
    @Test fun absentAndInvalidDisplayNeverInventARefreshRate() {
        assertEquals(DisplayRefreshSummary(null, emptyList()), DisplayRefreshSummary.from(null, emptyList()))
        assertEquals(DisplayRefreshSummary(null, listOf(90)), DisplayRefreshSummary.from(Float.NaN, listOf(0f,Float.POSITIVE_INFINITY,-1f,90f)))
    }
}
