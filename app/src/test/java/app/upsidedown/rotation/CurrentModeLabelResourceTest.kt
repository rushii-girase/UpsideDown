package app.upsidedown.rotation

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrentModeLabelResourceTest {
    @Test
    fun dashboardUsesTheCurrentModeStringResource() {
        val layout = File("src/main/res/layout/activity_rotation_control.xml").readText()

        assertTrue(
            "The current mode label must resolve through its Android string resource.",
            layout.contains("""android:text="@string/current_mode_label"""")
        )
    }
}
