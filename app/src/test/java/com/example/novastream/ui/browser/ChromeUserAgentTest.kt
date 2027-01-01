package com.example.novastream.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromeUserAgentTest {
    @Test
    fun `les marqueurs WebView sont retires`() {
        val default = "Mozilla/5.0 (Linux; Android 13; Pixel 7; wv) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Version/4.0 Chrome/120.0.0.0 Mobile Safari/537.36"
        val cleaned = chromeMobileUserAgent(default)
        assertFalse(cleaned.contains("; wv"))
        assertFalse(cleaned.contains("Version/"))
        assertTrue(cleaned.contains("Chrome/120.0.0.0"))
        assertTrue(cleaned.contains("(KHTML, like Gecko) Chrome"))
    }

    @Test
    fun `un agent deja propre ne change pas`() {
        val chrome = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Mobile Safari/537.36"
        assertEquals(chrome, chromeMobileUserAgent(chrome))
    }

    @Test
    fun `facebook change l agent puis les autres sites le restaurent`() {
        val default = "Mozilla/5.0 (Linux; Android 13; Pixel 7; wv) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/4.0 Chrome/120.0.0.0 Mobile Safari/537.36"
        val facebook = browserUserAgent(default, "https://m.facebook.com/")
        assertFalse(facebook.contains("; wv"))
        assertFalse(facebook.contains("Version/"))
        assertEquals(default, browserUserAgent(default, "https://www.google.com/"))
    }
}
