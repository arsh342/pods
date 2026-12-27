package com.arsh.pods.presentation

import androidx.compose.ui.unit.dp
import com.arsh.pods.presentation.components.PageLayout
import com.arsh.pods.presentation.components.pageLayout
import org.junit.Assert.assertEquals
import org.junit.Test

class PageLayoutTest {
    @Test
    fun narrowOrShortWindowsKeepBottomTabs() {
        assertEquals(PageLayout.Compact, pageLayout(599.dp, 900.dp))
        assertEquals(PageLayout.Compact, pageLayout(900.dp, 359.dp))
    }

    @Test
    fun mediumWindowsUseSideTabsWithOnePane() {
        assertEquals(PageLayout.Rail, pageLayout(600.dp, 360.dp))
        assertEquals(PageLayout.Rail, pageLayout(759.dp, 900.dp))
        assertEquals(PageLayout.Rail, pageLayout(900.dp, 479.dp))
    }

    @Test
    fun unfoldedAndTabletWindowsSupportTwoPanes() {
        assertEquals(PageLayout.Split, pageLayout(760.dp, 480.dp))
        assertEquals(PageLayout.Split, pageLayout(800.dp, 800.dp))
        assertEquals(PageLayout.Split, pageLayout(1280.dp, 800.dp))
    }
}
