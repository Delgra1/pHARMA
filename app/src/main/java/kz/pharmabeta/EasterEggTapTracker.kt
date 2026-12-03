package kz.pharmabeta

/** Tracks taps on one designated UI element using a monotonic clock supplied by the caller. */
class EasterEggTapTracker(private val requiredTaps: Int = 5, private val windowMs: Long = 7_000L) {
    private var count = 0
    private var firstTapAt = 0L

    fun registerTap(nowElapsedRealtime: Long): Boolean {
        if (count == 0 || nowElapsedRealtime < firstTapAt || nowElapsedRealtime - firstTapAt > windowMs) {
            count = 1
            firstTapAt = nowElapsedRealtime
        } else {
            count++
        }
        if (count >= requiredTaps) {
            reset()
            return true
        }
        return false
    }

    fun reset() { count = 0; firstTapAt = 0L }
}
