package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.model.CustomAlarmItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CustomAlarmConfigTest {

    @Test
    fun `custom alarm enables math challenge and one-time repeat by default`() {
        val defaultConfig = CustomAlarmItem(
            id = 1,
            enabled = true,
            hour = 13,
            minute = 30
        )
        assertTrue(defaultConfig.requireMathChallenge)
        assertTrue(defaultConfig.isOneTime)
        assertEquals("مرة واحدة فقط", defaultConfig.repeatSummaryArabic())
        assertEquals("منبه حر", defaultConfig.displayTitle())

        val namedRepeating = CustomAlarmItem(
            id = 2,
            enabled = true,
            hour = 14,
            minute = 0,
            label = "  قيلولة الظهر  ",
            requireMathChallenge = false,
            repeatDays = setOf(Calendar.SATURDAY, Calendar.MONDAY)
        )
        assertEquals("قيلولة الظهر", namedRepeating.displayTitle())
        assertFalse(namedRepeating.requireMathChallenge)
        assertFalse(namedRepeating.isOneTime)
        assertEquals("السبت، الإثنين", namedRepeating.repeatSummaryArabic())
    }
}
