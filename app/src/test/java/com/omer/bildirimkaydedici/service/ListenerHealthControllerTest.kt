package com.omer.bildirimkaydedici.service

import org.junit.Assert.assertEquals
import org.junit.Test

class ListenerHealthControllerTest {

    @Test
    fun backoffDelayScalesAndCapsCleanly() {
        assertEquals(2_000L, ListenerHealthController.computeBackoffDelayMs(-1))
        assertEquals(2_000L, ListenerHealthController.computeBackoffDelayMs(0))
        assertEquals(5_000L, ListenerHealthController.computeBackoffDelayMs(1))
        assertEquals(15_000L, ListenerHealthController.computeBackoffDelayMs(2))
        assertEquals(30_000L, ListenerHealthController.computeBackoffDelayMs(3))
        assertEquals(60_000L, ListenerHealthController.computeBackoffDelayMs(4))
        assertEquals(60_000L, ListenerHealthController.computeBackoffDelayMs(99))
    }
}
