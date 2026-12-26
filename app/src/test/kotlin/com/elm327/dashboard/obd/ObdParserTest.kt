package com.elm327.dashboard.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdParserTest {

    @Test
    fun parseRpm_handlesSpacedAndCompactFrames() {
        // 0x1A = 26, 0xF8 = 248 -> (26*256 + 248) / 4 = 1726 RPM
        assertEquals(1726, ObdParser.parseRpm("41 0C 1A F8\r\n>"))
        assertEquals(1726, ObdParser.parseRpm("410C1AF8"))
        assertEquals(3500, ObdParser.parseRpm("SEARCHING...\r41 0C 36 B0>"))
    }

    @Test
    fun parseSpeed_andErrors() {
        assertEquals(120, ObdParser.parseSpeedKmh("41 0D 78"))
        assertEquals(0, ObdParser.parseSpeedKmh("410D00"))
        assertNull(ObdParser.parseSpeedKmh("NO DATA"))
        assertNull(ObdParser.parseSpeedKmh("UNABLE TO CONNECT"))
        assertNull(ObdParser.parseSpeedKmh("?"))
    }

    @Test
    fun parseTemperatures_andPercentages() {
        // 0x82 = 130 -> 130 - 40 = 90 °C
        assertEquals(90, ObdParser.parseCoolantTempC("41 05 82"))
        // 0x46 = 70 -> 70 - 40 = 30 °C
        assertEquals(30, ObdParser.parseIntakeAirTempC("41 0F 46"))
        // 0x8C = 140 -> 140 - 40 = 100 °C
        assertEquals(100, ObdParser.parseOilTempC("41 5C 8C"))

        // 0xFF = 255 -> 100%
        assertEquals(100f, ObdParser.parseEngineLoadPercent("41 04 FF")!!, 0.01f)
        // 0x80 = 128 -> ~50.2%
        assertEquals(50.2f, ObdParser.parseThrottlePercent("41 11 80")!!, 0.1f)
        assertEquals(50.2f, ObdParser.parseFuelLevelPercent("41 2F 80")!!, 0.1f)
    }

    @Test
    fun parseMap_Maf_Voltage_andMonitorStatus() {
        assertEquals(150, ObdParser.parseIntakeManifoldKpa("41 0B 96"))
        // 0x0A28 = 2600 -> 26.00 g/s
        assertEquals(26.0f, ObdParser.parseMafGramsPerSec("41 10 0A 28")!!, 0.01f)
        assertEquals(14.2f, ObdParser.parseBatteryVoltage("14.2V\r>")!!, 0.01f)
        assertNull(ObdParser.parseBatteryVoltage("NO DATA"))

        // MIL ON (bit 7 = 1) + 3 DTCs -> 0x83
        val status = ObdParser.parseMonitorStatus("41 01 83 07 65 00")!!
        assertTrue(status.first)
        assertEquals(3, status.second)

        // MIL OFF + 0 DTCs -> 0x00
        val okStatus = ObdParser.parseMonitorStatus("41 01 00 07 65 00")!!
        assertFalse(okStatus.first)
        assertEquals(0, okStatus.second)
    }

    @Test
    fun parseMode03Dtcs_decodesStandardAndCanFrames() {
        // ISO-CAN format with count byte 02 + P0171 (0171) + P0420 (0420)
        val canDtcs = ObdParser.parseMode03Dtcs("43 02 01 71 04 20")
        assertEquals(listOf("P0171", "P0420"), canDtcs.map { it.code })

        // Classic format with 0000 padding and U0100 (C100) + C0035 (4035)
        val classicDtcs = ObdParser.parseMode03Dtcs("43 C1 00 40 35 00 00")
        assertEquals(listOf("U0100", "C0035"), classicDtcs.map { it.code })
    }

    @Test
    fun estimateGear_andConsumption() {
        assertEquals("OFF", ObdParser.estimateGear(rpm = 0, speedKmh = 0))
        assertEquals("N", ObdParser.estimateGear(rpm = 850, speedKmh = 0))
        assertEquals("1", ObdParser.estimateGear(rpm = 3000, speedKmh = 25))
        assertEquals("4", ObdParser.estimateGear(rpm = 3500, speedKmh = 100))

        // At 100 km/h and 20 g/s MAF -> ~6.57 L/100km
        val l100 = ObdParser.estimateConsumptionL100(20f, 100)!!
        assertEquals(6.57f, l100, 0.2f)
        assertNull(ObdParser.estimateConsumptionL100(5f, 0))
    }

    @Test
    fun unitConversions() {
        assertEquals(100, ObdParser.formatSpeed(100, useMph = false))
        assertEquals(62, ObdParser.formatSpeed(100, useMph = true))
        assertEquals(90, ObdParser.formatTemp(90, useFahrenheit = false))
        assertEquals(194, ObdParser.formatTemp(90, useFahrenheit = true))
    }
}
