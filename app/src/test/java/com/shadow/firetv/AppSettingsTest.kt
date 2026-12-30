package com.shadow.firetv

import android.content.SharedPreferences
import com.shadow.firetv.core.settings.AppSettings
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {

    @Test
    fun `intro is enabled by default`() {
        assertTrue(AppSettings.createForTesting().isIntroEnabled())
    }

    @Test
    fun `intro setting is read from and written to preferences`() {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        val prefs = mockk<SharedPreferences> {
            every { getBoolean("intro_enabled", true) } returns false
            every { edit() } returns editor
        }
        every { editor.putBoolean(any(), any()) } returns editor
        val settings = AppSettings.createForTesting(prefs)

        assertFalse(settings.isIntroEnabled())
        settings.setIntroEnabled(true)
        verify { editor.putBoolean("intro_enabled", true) }
    }
}
