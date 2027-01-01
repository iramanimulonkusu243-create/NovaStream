package com.example.novastream.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsNetworkTest {
    @Test
    fun seulesLesErreursHttpTemporairesSontRetentees() {
        assertFalse(HlsNetwork.HttpStatusException(404).isRetryable)
        assertFalse(HlsNetwork.HttpStatusException(403).isRetryable)
        assertTrue(HlsNetwork.HttpStatusException(408).isRetryable)
        assertTrue(HlsNetwork.HttpStatusException(429).isRetryable)
        assertTrue(HlsNetwork.HttpStatusException(503).isRetryable)
    }
}
