package app.upsidedown.rotation.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeManagerTest {

    @Test
    fun fromNameOrDefault_handlesValidUnknownAndNull() {
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault(null))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault(""))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault("   "))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault("DOES_NOT_EXIST"))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault("CLASSIC"))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault("pocket_instrument"))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault("m3_expressive_bento"))
        assertEquals(AppThemeMode.POCKET_INSTRUMENT, AppThemeMode.fromNameOrDefault("POCKET_INSTRUMENT"))
        assertEquals(AppThemeMode.M3_EXPRESSIVE_BENTO, AppThemeMode.fromNameOrDefault("M3_EXPRESSIVE_BENTO"))
    }

    @Test
    fun themeModes_haveDistinctStylesAndMetadata() {
        val modes = AppThemeMode.values()
        assertEquals(2, modes.size)
        assertEquals(2, modes.map { it.styleRes }.toSet().size)
        assertEquals(2, modes.map { it.label }.toSet().size)
        assertNotEquals(AppThemeMode.POCKET_INSTRUMENT.styleRes, AppThemeMode.M3_EXPRESSIVE_BENTO.styleRes)
        modes.forEach { mode ->
            assertTrue(mode.label.isNotBlank())
            assertTrue(mode.subtitle.isNotBlank())
            assertEquals(mode, AppThemeMode.fromNameOrDefault(mode.name))
        }
    }
}
