package kz.pharmabeta

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EasterEggTapTrackerTest {
    @Test fun activatesOnFiveTapsWithinSevenSeconds() {
        val tracker = EasterEggTapTracker()
        for (t in listOf(100L, 500L, 900L, 1300L)) assertFalse(tracker.registerTap(t))
        assertTrue(tracker.registerTap(1700L))
    }

    @Test fun resetsAfterWindowExpires() {
        val tracker = EasterEggTapTracker()
        assertFalse(tracker.registerTap(100L))
        assertFalse(tracker.registerTap(200L))
        assertFalse(tracker.registerTap(7201L))
        assertFalse(tracker.registerTap(7300L))
    }

    @Test fun resetsAfterActivation() {
        val tracker = EasterEggTapTracker()
        for (t in listOf(1L, 2L, 3L, 4L)) assertFalse(tracker.registerTap(t))
        assertTrue(tracker.registerTap(5L))
        assertFalse(tracker.registerTap(6L))
    }
}
