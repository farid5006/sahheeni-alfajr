package com.farid.sahheenialfajr

import com.farid.sahheenialfajr.model.CalcMethodOption
import org.junit.Assert.assertEquals
import org.junit.Test

class CalcMethodOptionTest {

    @Test
    fun `country codes map to expected calculation methods`() {
        assertEquals(CalcMethodOption.EGYPTIAN, CalcMethodOption.fromCountryCode("EG"))
        assertEquals(CalcMethodOption.EGYPTIAN, CalcMethodOption.fromCountryCode("eg"))
        assertEquals(CalcMethodOption.UMM_AL_QURA, CalcMethodOption.fromCountryCode("SA"))
        assertEquals(CalcMethodOption.DUBAI, CalcMethodOption.fromCountryCode("AE"))
        assertEquals(CalcMethodOption.KUWAIT, CalcMethodOption.fromCountryCode("KW"))
        assertEquals(CalcMethodOption.QATAR, CalcMethodOption.fromCountryCode("QA"))
        assertEquals(CalcMethodOption.TURKEY, CalcMethodOption.fromCountryCode("TR"))
        assertEquals(CalcMethodOption.NORTH_AMERICA, CalcMethodOption.fromCountryCode("US"))
        assertEquals(CalcMethodOption.MUSLIM_WORLD_LEAGUE, CalcMethodOption.fromCountryCode("XX"))
        assertEquals(CalcMethodOption.MUSLIM_WORLD_LEAGUE, CalcMethodOption.fromCountryCode(null))
    }
}
