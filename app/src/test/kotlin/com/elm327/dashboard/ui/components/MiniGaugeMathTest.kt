package com.elm327.dashboard.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniGaugeMathTest {

    @Test
    fun leftToRight_mapsMinMidMaxAndActiveArc() {
        assertEquals(
            MiniGaugeMath.START_ANGLE,
            MiniGaugeMath.valueToAngle(0f, 0f, 100f, MiniGaugeMode.LEFT_TO_RIGHT),
            0.01f,
        )
        assertEquals(
            MiniGaugeMath.CENTER_ANGLE,
            MiniGaugeMath.valueToAngle(50f, 0f, 100f, MiniGaugeMode.LEFT_TO_RIGHT),
            0.01f,
        )
        assertEquals(
            MiniGaugeMath.END_ANGLE,
            MiniGaugeMath.valueToAngle(100f, 0f, 100f, MiniGaugeMode.LEFT_TO_RIGHT),
            0.01f,
        )

        val (start, sweep) = MiniGaugeMath.activeArc(75f, 0f, 100f, MiniGaugeMode.LEFT_TO_RIGHT)
        assertEquals(150f, start, 0.01f)
        assertEquals(180f, sweep, 0.01f)
    }

    @Test
    fun centerZero_placesZeroVerticallyAndSwingsLeftAndRight() {
        // Asymmetric boost range: -1.0 bar (left) <- 0.0 bar (vertical 270°) -> +1.5 bar (right)
        assertEquals(
            270f,
            MiniGaugeMath.valueToAngle(0f, -1.0f, 1.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 0f),
            0.01f,
        )
        assertEquals(
            150f,
            MiniGaugeMath.valueToAngle(-1.0f, -1.0f, 1.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 0f),
            0.01f,
        )
        assertEquals(
            390f,
            MiniGaugeMath.valueToAngle(1.5f, -1.0f, 1.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 0f),
            0.01f,
        )
        // Halfway vacuum (-0.5 bar) -> 210° (60° left of vertical)
        val (negStart, negSweep) = MiniGaugeMath.activeArc(-0.5f, -1.0f, 1.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 0f)
        assertEquals(270f, negStart, 0.01f)
        assertEquals(-60f, negSweep, 0.01f)

        // Halfway boost (+0.75 bar) -> 330° (60° right of vertical)
        val (posStart, posSweep) = MiniGaugeMath.activeArc(0.75f, -1.0f, 1.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 0f)
        assertEquals(270f, posStart, 0.01f)
        assertEquals(60f, posSweep, 0.01f)
    }

    @Test
    fun centerZero_supportsNonZeroVerticalReferenceLikeBatteryVoltage() {
        // Battery: 10.5V (left) <- 13.0V (vertical) -> 15.5V (right)
        assertEquals(
            270f,
            MiniGaugeMath.valueToAngle(13.0f, 10.5f, 15.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 13.0f),
            0.01f,
        )
        val (_, lowSweep) = MiniGaugeMath.activeArc(11.75f, 10.5f, 15.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 13.0f)
        assertTrue(lowSweep < 0f)
        assertEquals(-60f, lowSweep, 0.01f)

        val (_, highSweep) = MiniGaugeMath.activeArc(14.25f, 10.5f, 15.5f, MiniGaugeMode.CENTER_ZERO, zeroValue = 13.0f)
        assertEquals(60f, highSweep, 0.01f)
    }
}
