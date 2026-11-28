package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.model.CustomAlarmConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomAlarmConfigTest {

    @Test
    fun `custom alarm enables math challenge by default and handles blank or custom labels`() {
        val defaultConfig = CustomAlarmConfig(
            enabled = true,
            hour = 13,
            minute = 30,
            label = ""
        )
        assertTrue(defaultConfig.requireMathChallenge)
        assertEquals("منبه القيلولة أو الوقت الثابت", defaultConfig.displayTitle())
        assertEquals("المنبه الحر", defaultConfig.displayTitle("المنبه الحر"))

        val namedConfig = CustomAlarmConfig(
            enabled = true,
            hour = 14,
            minute = 0,
            label = "  قيلولة الظهر  ",
            requireMathChallenge = false
        )
        assertEquals("قيلولة الظهر", namedConfig.displayTitle())
        assertEquals(false, namedConfig.requireMathChallenge)
    }
}
