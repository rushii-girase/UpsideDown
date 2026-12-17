package app.upsidedown.rotation.rotation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationSessionCoordinatorTest {
    @Test
    fun stopRestoresBothSavedValues() {
        val original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2)
        val settings = FakeRotationSettings(original)
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)

        assertEquals(RotationOperationResult.Success, coordinator.start())
        assertEquals(RotationOperationResult.Success, coordinator.setMode(RotationMode.LANDSCAPE))
        assertEquals(RotationOperationResult.Success, coordinator.stop())

        assertEquals(original, settings.snapshot)
        assertNull(store.load())
    }

    @Test
    fun startDoesNotReplaceExistingSnapshot() {
        val original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2)
        val settings = FakeRotationSettings(original)
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)

        coordinator.start()
        coordinator.setMode(RotationMode.LANDSCAPE)
        assertEquals(RotationOperationResult.Success, coordinator.start())

        assertEquals(original, store.load()?.original)
        assertEquals(RotationMode.LANDSCAPE, store.load()?.mode)
    }

    @Test
    fun startAfterStopBeginsInAuto() {
        val original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2)
        val settings = FakeRotationSettings(original)
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)

        coordinator.start()
        coordinator.setMode(RotationMode.LANDSCAPE)
        coordinator.stop()
        assertEquals(RotationOperationResult.Success, coordinator.start())

        assertEquals(RotationMode.AUTO, store.load()?.mode)
    }

    @Test
    fun failedRestoreRetainsSnapshot() {
        val original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2)
        val settings = FakeRotationSettings(original)
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)
        coordinator.start()
        settings.failRestore = true

        assertTrue(coordinator.stop() is RotationOperationResult.Failure)
        assertEquals(original, store.load()?.original)
    }

    @Test
    fun lockCurrentUsesDisplayRotation() {
        val settings = FakeRotationSettings(RotationSnapshot(autoRotateEnabled = true, userRotation = 0))
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)
        coordinator.start()

        assertEquals(RotationOperationResult.Success, coordinator.lockCurrent(2))

        assertEquals(RotationMode.REVERSE_PORTRAIT, store.load()?.mode)
        assertEquals(RotationSnapshot(autoRotateEnabled = false, userRotation = 2), settings.snapshot)
    }

    @Test
    fun startRequiresWritePermission() {
        val settings = FakeRotationSettings(RotationSnapshot(autoRotateEnabled = true, userRotation = 0))
        settings.canWrite = false
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)

        assertEquals(RotationOperationResult.PermissionRequired, coordinator.start())
        assertNull(store.load())
    }

    @Test
    fun failedSettingsWriteIsNotReportedAsSuccess() {
        val settings = FakeRotationSettings(RotationSnapshot(autoRotateEnabled = false, userRotation = 2))
        settings.failApply = true
        val store = FakeRotationSessionStore()
        val coordinator = RotationSessionCoordinator(settings, store)

        assertTrue(coordinator.start() is RotationOperationResult.Failure)
        assertEquals(RotationSnapshot(autoRotateEnabled = false, userRotation = 2), store.load()?.original)
    }
}

private class FakeRotationSettings(var snapshot: RotationSnapshot) : RotationSettings {
    var canWrite = true
    var failApply = false
    var failRestore = false

    override fun canWrite(): Boolean = canWrite

    override fun readSnapshot(): RotationSnapshot = snapshot

    override fun applyMode(mode: RotationMode) {
        check(!failApply) { "Settings write failed" }
        snapshot = when (mode) {
            RotationMode.AUTO -> snapshot.copy(autoRotateEnabled = true)
            RotationMode.PORTRAIT -> snapshot.copy(autoRotateEnabled = false, userRotation = 0)
            RotationMode.LANDSCAPE -> snapshot.copy(autoRotateEnabled = false, userRotation = 1)
            RotationMode.REVERSE_PORTRAIT -> snapshot.copy(autoRotateEnabled = false, userRotation = 2)
            RotationMode.REVERSE_LANDSCAPE -> snapshot.copy(autoRotateEnabled = false, userRotation = 3)
        }
    }

    override fun restore(snapshot: RotationSnapshot) {
        check(!failRestore) { "Settings restore failed" }
        this.snapshot = snapshot
    }
}

private class FakeRotationSessionStore : RotationSessionStore {
    private var session: ActiveRotationSession? = null

    override fun load(): ActiveRotationSession? = session

    override fun save(session: ActiveRotationSession) {
        this.session = session
    }

    override fun clear() {
        session = null
    }
}
