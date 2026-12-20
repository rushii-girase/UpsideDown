package app.upsidedown.rotation.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeManagerTest {

    @Test
    fun fromNameOrDefault_handlesValidUnknownAndNull() {
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault(null))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault(""))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault("   "))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault("DOES_NOT_EXIST"))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault("pocket_instrument"))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault("CLASSIC"))
        assertEquals(AppThemeMode.POCKET_INSTRUMENT, AppThemeMode.fromNameOrDefault("POCKET_INSTRUMENT"))
    }

    @Test
    fun themeModes_haveDistinctStylesAndMetadata() {
        val modes = AppThemeMode.values()
        assertEquals(2, modes.size)
        assertNotEquals(AppThemeMode.CLASSIC.styleRes, AppThemeMode.POCKET_INSTRUMENT.styleRes)
        modes.forEach { mode ->
            assertTrue(mode.label.isNotBlank())
            assertTrue(mode.subtitle.isNotBlank())
            assertEquals(mode, AppThemeMode.fromNameOrDefault(mode.name))
        }
    }
}
