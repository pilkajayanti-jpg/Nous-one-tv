package com.example

import com.example.util.parseRtmpTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RtmpTargetParserTest {

    @Test
    fun `parses YouTube Live rtmps endpoint correctly`() {
        val parsed = parseRtmpTarget(
            serverUrl = "rtmps://a.rtmps.youtube.com/live2",
            streamKeyInput = "abcd-1234-efgh-5678"
        )
        assertTrue(parsed.isTls)
        assertEquals("a.rtmps.youtube.com", parsed.host)
        assertEquals(443, parsed.port)
        assertEquals("live2", parsed.app)
        assertEquals("rtmps://a.rtmps.youtube.com/live2", parsed.tcUrl)
        assertEquals("abcd-1234-efgh-5678", parsed.streamKey)
    }

    @Test
    fun `parses TikTok Live rtmps endpoint and preserves query stream key`() {
        val parsed = parseRtmpTarget(
            serverUrl = "rtmps://push-rtmp-l11-sg.tiktokcdn.com/game",
            streamKeyInput = "stream-999?expire=1700000000&sign=xyz"
        )
        assertTrue(parsed.isTls)
        assertEquals("push-rtmp-l11-sg.tiktokcdn.com", parsed.host)
        assertEquals(443, parsed.port)
        assertEquals("game", parsed.app)
        assertEquals("rtmps://push-rtmp-l11-sg.tiktokcdn.com/game", parsed.tcUrl)
        assertEquals("stream-999?expire=1700000000&sign=xyz", parsed.streamKey)
    }

    @Test
    fun `parses Facebook and Instagram explicit port 443 trailing slash URLs`() {
        val fb = parseRtmpTarget(
            serverUrl = "rtmps://live-api-s.facebook.com:443/rtmp/",
            streamKeyInput = "FB-123456-0-AbCdEf"
        )
        assertTrue(fb.isTls)
        assertEquals("live-api-s.facebook.com", fb.host)
        assertEquals(443, fb.port)
        assertEquals("rtmp", fb.app)
        assertEquals("rtmps://live-api-s.facebook.com:443/rtmp", fb.tcUrl)
        assertEquals("FB-123456-0-AbCdEf", fb.streamKey)

        val ig = parseRtmpTarget(
            serverUrl = "rtmps://live-upload.instagram.com:443/rtmp/",
            streamKeyInput = "180000000?s_bl=1"
        )
        assertTrue(ig.isTls)
        assertEquals("live-upload.instagram.com", ig.host)
        assertEquals(443, ig.port)
        assertEquals("rtmp", ig.app)
        assertEquals("rtmps://live-upload.instagram.com:443/rtmp", ig.tcUrl)
        assertEquals("180000000?s_bl=1", ig.streamKey)
    }

    @Test
    fun `parses plain RTMP studio ingest URL`() {
        val parsed = parseRtmpTarget(
            serverUrl = "rtmp://live.nousonetv.id/live",
            streamKeyInput = "nous-cam-1"
        )
        assertFalse(parsed.isTls)
        assertEquals("live.nousonetv.id", parsed.host)
        assertEquals(1935, parsed.port)
        assertEquals("live", parsed.app)
        assertEquals("rtmp://live.nousonetv.id/live", parsed.tcUrl)
        assertEquals("nous-cam-1", parsed.streamKey)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-rtmp schemes`() {
        parseRtmpTarget("https://youtube.com/live/123", "key")
    }
}
