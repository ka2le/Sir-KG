package dev.kalle.training

import org.junit.Assert.*
import org.junit.Test

class TapeMotionChecks {
    @Test fun travelStartsInBothDirectionsAndDwellsBeforeTheNextValue() {
        assertEquals(.2f, TapeMotion.position(.14f), .0001f)
        assertEquals(-.2f, TapeMotion.position(-.14f), .0001f)
        for (distance in listOf(.7f, .8f, .95f, 1f)) {
            assertEquals(1f, TapeMotion.position(distance), .0001f)
            assertEquals(-1f, TapeMotion.position(-distance), .0001f)
        }
        assertEquals(1.2f, TapeMotion.position(1.14f), .0001f)
        assertEquals(-1.2f, TapeMotion.position(-1.14f), .0001f)
    }

    @Test fun TravelAndReversalAreContinuousAndInterruptedSettlingCanResume() {
        val positions = (-400..400).map { TapeMotion.position(it / 100f) }
        assertTrue(positions.zipWithNext().all { (a, b) -> b >= a && b - a < .015f })
        for (position in listOf(-2.8f, -.3f, 0f, .3f, 1f, 2.8f)) {
            assertEquals(position, TapeMotion.position(TapeMotion.distance(position)), .0001f)
        }
    }
}
