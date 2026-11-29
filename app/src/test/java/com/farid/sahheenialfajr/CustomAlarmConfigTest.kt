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
        assertEquals("مرة واحدة فقط", defaultConfig.repeatSummary(isArabic = true))
        assertEquals("Once only", defaultConfig.repeatSummary(isArabic = false))
        assertEquals("منبه حر", defaultConfig.displayTitle())

        val namedRepeating = CustomAlarmItem(
            id = 2,
            enabled = true,
            hour = 14,
            minute = 0,
            label = "  قيلولة الظهر  ",
            requireMathChallenge = false,
            repeatDays = setOf(Calendar.SATURDAY, Calendar.MONDAY, 99)
        )
        assertEquals("قيلولة الظهر", namedRepeating.displayTitle())
        assertFalse(namedRepeating.requireMathChallenge)
        assertFalse(namedRepeating.isOneTime)
        assertEquals(setOf(Calendar.SATURDAY, Calendar.MONDAY), namedRepeating.validRepeatDays)
        assertEquals("السبت، الإثنين", namedRepeating.repeatSummary(isArabic = true))
        assertEquals("Sat, Mon", namedRepeating.repeatSummary(isArabic = false))
    }
}
