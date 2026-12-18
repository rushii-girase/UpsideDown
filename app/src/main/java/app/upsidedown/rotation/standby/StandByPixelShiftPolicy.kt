package app.upsidedown.rotation.standby

object StandByPixelShiftPolicy {
    private val OFFSETS = listOf(
        0 to 0,
        3 to -2,
        6 to 0,
        4 to 3,
        0 to 4,
        -4 to 3,
        -6 to 0,
        -3 to -2,
        0 to -4
    )

    fun offsetForStep(step: Int, enabled: Boolean): Pair<Int, Int> {
        if (!enabled) return 0 to 0
        val index = Math.floorMod(step, OFFSETS.size)
        return OFFSETS[index]
    }
}
