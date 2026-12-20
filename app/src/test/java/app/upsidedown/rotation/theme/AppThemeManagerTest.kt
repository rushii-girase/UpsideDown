package app.upsidedown.rotation.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeManagerTest {

    @Test
    fun fromNameOrDefault_handlesValidUnknownAndNull() {
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault(null))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault(""))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault("DOES_NOT_EXIST"))
        assertEquals(AppThemeMode.CLASSIC, AppThemeMode.fromNameOrDefault("CLASSIC"))
        assertEquals(AppThemeMode.POCKET_INSTRUMENT, AppThemeMode.fromNameOrDefault("POCKET_INSTRUMENT"))
    }
}
