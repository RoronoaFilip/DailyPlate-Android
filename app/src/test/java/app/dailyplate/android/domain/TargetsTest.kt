package app.dailyplate.android.domain

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TargetsTest {
    @Test
    fun progressRoundsToWholePercentAndRejectsUnsetTarget() {
        assertEquals(67, targetProgressPercent(BigDecimal("2"), BigDecimal("3")))
        assertNull(targetProgressPercent(BigDecimal("2"), BigDecimal.ZERO))
    }
}
