package dev.kalle.training

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

/** One row of finger travel: move to the next value for 70%, then hold it centred for 30%. */
internal object TapeMotion {
    private const val Travel = .7f
    fun position(distance: Float): Float {
        val magnitude = abs(distance)
        val whole = floor(magnitude)
        return sign(distance) * (whole + ((magnitude - whole) / Travel).coerceAtMost(1f))
    }

    /** Resume an interrupted settling animation without jumping to a different position. */
    fun distance(position: Float): Float {
        val magnitude = abs(position)
        val whole = floor(magnitude)
        return sign(position) * (whole + (magnitude - whole) * Travel)
    }
}
