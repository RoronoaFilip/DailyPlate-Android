package app.dailyplate.android.domain

import java.math.BigDecimal
import java.math.RoundingMode

fun targetProgressPercent(current: BigDecimal, target: BigDecimal): Int? {
    if (target.signum() <= 0) return null
    return current.multiply(BigDecimal("100")).divide(target, 0, RoundingMode.HALF_UP).toInt()
}
