package com.wdtt.client

import org.junit.Assert.assertEquals
import org.junit.Test

class LanBypassTest {
    @Test
    fun retainsPrefixesAndPreservesManualRules() {
        val manual = "192.168.33.0/24\n203.0.113.1"
        assertEquals(manual, withLanBypassRoutes(manual, false))
        assertEquals(
            listOf("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "169.254.0.0/16",
                "192.168.33.0/24", "203.0.113.1"),
            BypassRoutes.parseRules(withLanBypassRoutes(manual, true))
        )
    }
}
