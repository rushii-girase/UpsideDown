package app.upsidedown.rotation.widgets

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetAccentTest {
    @Test
    fun `fromNameOrDefault resolves DYNAMIC and falls back to TEAL`() {
        assertEquals(WidgetAccent.DYNAMIC, WidgetAccent.fromNameOrDefault("DYNAMIC"))
        assertEquals(WidgetAccent.TEAL, WidgetAccent.fromNameOrDefault("UNKNOWN"))
    }
}
