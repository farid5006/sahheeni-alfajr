package com.farid.sahheenialfajr

import android.media.AudioManager
import com.farid.sahheenialfajr.alarm.AlarmForegroundService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmVolumeStreamTest {

    @Test
    fun watchesAlarmMusicAccessibilityAndRingStreamsForVolumeDucking() {
        assertTrue(AlarmForegroundService.isDuckTriggerStream(AudioManager.STREAM_ALARM))
        assertTrue(AlarmForegroundService.isDuckTriggerStream(AudioManager.STREAM_MUSIC))
        assertTrue(AlarmForegroundService.isDuckTriggerStream(AudioManager.STREAM_ACCESSIBILITY))
        assertTrue(AlarmForegroundService.isDuckTriggerStream(AudioManager.STREAM_RING))

        assertFalse(AlarmForegroundService.isDuckTriggerStream(AudioManager.STREAM_VOICE_CALL))
        assertFalse(AlarmForegroundService.isDuckTriggerStream(-1))
    }
}
