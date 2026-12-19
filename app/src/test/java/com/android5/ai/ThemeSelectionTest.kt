package com.android5.ai

import org.junit.Assert.*
import org.junit.Test

class ThemeSelectionTest {
    @Test fun everyThemeRoundTripsAndUnknownModesFallBack() {
        assertEquals(AppearanceOptions.themes.size, AppearanceOptions.themes.distinct().size)
        for (theme in AppearanceOptions.themes) assertEquals(theme, AppearanceOptions.theme(theme))
        assertEquals("dynamic", AppearanceOptions.theme("unknown"))
        assertEquals("forest", AppearanceOptions.theme("old_android"))
        assertEquals("ocean", AppearanceOptions.theme("holo"))
    }

    @Test fun forcedDarkAndLightOverrideDevicePreference() {
        assertTrue(AppearanceOptions.isDark("dark", false))
        assertFalse(AppearanceOptions.isDark("light", true))
        assertTrue(AppearanceOptions.isDark("miuix_dark", false))
        assertFalse(AppearanceOptions.isDark("miuix_light", true))
        assertTrue(AppearanceOptions.isDark("miuix", true))
        assertFalse(AppearanceOptions.isDark("miuix", false))
        assertTrue(AppearanceOptions.isMiuix("miuix"))
        assertTrue(AppearanceOptions.isMiuix("miuix_light"))
        assertTrue(AppearanceOptions.isMiuix("miuix_dark"))
        assertFalse(AppearanceOptions.isMiuix("dynamic"))
    }
}
