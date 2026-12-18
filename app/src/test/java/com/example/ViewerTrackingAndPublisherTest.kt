package com.example

import com.example.data.model.Article
import com.example.data.model.LiveChannel
import com.example.ui.viewmodel.ViewerTrackingHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerTrackingAndPublisherTest {
    @Test
    fun markViewedIfNew_deduplicatesWithinSessionAndRejectsBlank() {
        val seen = mutableSetOf<String>()
        assertFalse(ViewerTrackingHelper.markViewedIfNew(seen, ""))
        assertFalse(ViewerTrackingHelper.markViewedIfNew(seen, "   "))
        assertTrue(ViewerTrackingHelper.markViewedIfNew(seen, "art_001"))
        assertFalse(ViewerTrackingHelper.markViewedIfNew(seen, "art_001"))
        assertFalse(ViewerTrackingHelper.markViewedIfNew(seen, " art_001 "))
        assertTrue(ViewerTrackingHelper.markViewedIfNew(seen, "art_002"))
    }

    @Test
    fun applyArticleViewDeltas_mergesLocalIncrementsOnlyForMatchingIds() {
        val articles = listOf(
            Article(id = "art_1", title = "Berita Satu", viewsCount = 120L),
            Article(id = "art_2", title = "Berita Dua", viewsCount = 50L)
        )
        val merged = ViewerTrackingHelper.applyArticleViewDeltas(
            articles = articles,
            deltas = mapOf("art_1" to 3L, "art_missing" to 10L)
        )
        assertEquals(123L, merged[0].viewsCount)
        assertEquals(50L, merged[1].viewsCount)
    }

    @Test
    fun applyLiveViewDeltas_mergesViewerCountsCleanly() {
        val channels = listOf(
            LiveChannel(id = "ch_utama", name = "NOUS1 Utama", viewerCount = 18_420L),
            LiveChannel(id = "ch_ekonomi", name = "NOUS1 Ekonomi", viewerCount = 7_310L)
        )
        val merged = ViewerTrackingHelper.applyLiveViewDeltas(
            channels = channels,
            deltas = mapOf("ch_utama" to 5L, "ch_ekonomi" to 2L)
        )
        assertEquals(18_425L, merged[0].viewerCount)
        assertEquals(7_312L, merged[1].viewerCount)
    }
}
