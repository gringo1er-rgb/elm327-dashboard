package com.elm327.dashboard.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun parseSupportedPids_decodesBitmask() {
        // 0xBE = 1011 1110 -> PIDs 01, 03, 04, 05, 06, 07
        // 0x3E = 0011 1110 -> PIDs 0B, 0C, 0D, 0E, 0F
        // 0xA8 = 1010 1000 -> PIDs 11, 13, 15
        // 0x13 = 0001 0011 -> PIDs 1C, 1F, 20
        val pids = ObdParser.parseSupportedPids("41 00 BE 3E A8 13", "00")
        assertTrue("0104" in pids)
        assertTrue("0105" in pids)
        assertTrue("010B" in pids)
        assertTrue("010C" in pids)
        assertTrue("010D" in pids)
        assertTrue("010F" in pids)
        assertTrue("0111" in pids)
        assertTrue("0120" in pids)
        assertFalse("0110" in pids) // MAF absent (Speed-Density car like Twingo 2!)
    }

    @Test
    fun parseThrottleFallbackPids_worksForRenaultAndNissan() {
        // Relative throttle position 0145 = 0x80 -> ~50.2%
        assertEquals(50.2f, ObdParser.parseThrottlePercent("41 45 80", "45")!!, 0.1f)
        // Accelerator pedal D 0149 = 0x40 -> ~25.1%
        assertEquals(25.1f, ObdParser.parseThrottlePercent("41 49 40", "49")!!, 0.1f)
        // Relative accelerator pedal 015A = 0xFF -> 100%
        assertEquals(100f, ObdParser.parseThrottlePercent("41 5A FF", "5A")!!, 0.1f)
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
    fun parseMap_Maf_FuelRate_Voltage_andMonitorStatus() {
        assertEquals(150, ObdParser.parseIntakeManifoldKpa("41 0B 96"))
        // 0x0A28 = 2600 -> 26.00 g/s
        assertEquals(26.0f, ObdParser.parseMafGramsPerSec("41 10 0A 28")!!, 0.01f)
        // PID 015E: 0x0064 = 100 -> 100 / 20 = 5.0 L/h
        assertEquals(5.0f, ObdParser.parseFuelRateLPerHour("41 5E 00 64")!!, 0.01f)
        // PID 0142: 0x3714 = 14100 -> 14.1 V
        assertEquals(14.1f, ObdParser.parseControlModuleVoltage("41 42 37 14")!!, 0.01f)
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
    fun estimateFuelFlow_speedDensityWithoutMaf_matchesReal1200ccCar() {
        // 1.2L petrol cruising at 90 km/h, 2800 RPM, MAP 55 kPa, IAT 25 °C -> ~5.26 L/100 km
        val cruise = ObdParser.estimateFuelFlow(
            rpm = 2800,
            speedKmh = 90,
            directFuelRateLPerHour = null,
            mafGramsPerSec = null,
            mapKpa = 55,
            intakeAirTempC = 25,
            engineLoadPercent = 45f,
            displacementLiters = 1.2f,
            fuelType = FuelType.PETROL,
            volumetricEfficiencyPercent = 80,
        )
        assertNotNull(cruise)
        assertEquals("MAP Speed-Density", cruise!!.source)
        assertEquals(4.73f, cruise.litersPerHour, 0.25f)
        assertEquals(5.26f, cruise.litersPer100Km!!, 0.3f)

        // Idling at 0 km/h -> L/h is provided, L/100km is null
        val idle = ObdParser.estimateFuelFlow(
            rpm = 750,
            speedKmh = 0,
            directFuelRateLPerHour = null,
            mafGramsPerSec = null,
            mapKpa = 32,
            intakeAirTempC = 25,
            engineLoadPercent = 22f,
            displacementLiters = 1.2f,
        )
        assertNotNull(idle)
        assertNull(idle!!.litersPer100Km)
        assertEquals(0.74f, idle.litersPerHour, 0.2f)
    }

    @Test
    fun estimateFuelFlow_loadFallbackWhenNeitherMafNorMap() {
        val est = ObdParser.estimateFuelFlow(
            rpm = 2500,
            speedKmh = 80,
            directFuelRateLPerHour = null,
            mafGramsPerSec = null,
            mapKpa = null,
            intakeAirTempC = null,
            engineLoadPercent = 40f,
            displacementLiters = 1.2f,
        )
        assertNotNull(est)
        assertEquals("Charge + Régime", est!!.source)
        assertTrue(est.litersPer100Km!! in 3.0f..10.0f)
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
    fun parseVin_decodesCanIsoTpAndKwp2000Offline() {
        // CAN ISO-TP multi-frame: "SJNFAAE12U0123456" (Nissan Note 2)
        // ASCII hex: S=53 J=4A N=4E F=46 A=41 A=41 E=45 1=31 2=32 U=55 0=30 1=31 2=32 3=33 4=34 5=35 6=36
        val canRaw = """
            014
            0:490201534A4E
            1:46414145313255
            2:30313233343536
            >
        """.trimIndent()
        val nissanVin = ObdParser.parseVin(canRaw)
        assertEquals("SJNFAAE12U0123456", nissanVin)
        val nissanDecoded = VinDecoder.decode(nissanVin!!)
        assertEquals("Nissan", nissanDecoded.manufacturer)
        assertEquals("Nissan (3456)", nissanDecoded.suggestedName)

        // KWP2000 / ISO 9141-2 multi-line: "VF1CN040541234567" (Renault Twingo 2)
        // ASCII hex: V=56 F=46 1=31 C=43 N=4E 0=30 4=34 0=30 5=35 4=34 1=31 2=32 3=33 4=34 5=35 6=36 7=37
        val kwpRaw = """
            49 02 01 00 00 00 56
            49 02 02 46 31 43 4E
            49 02 03 30 34 30 35
            49 02 04 34 31 32 33
            49 02 05 34 35 36 37
            >
        """.trimIndent()
        val renaultVin = ObdParser.parseVin(kwpRaw)
        assertEquals("VF1CN040541234567", renaultVin)
        val renaultDecoded = VinDecoder.decode(renaultVin!!)
        assertEquals("Renault", renaultDecoded.manufacturer)
        assertEquals("Renault (4567)", renaultDecoded.suggestedName)

        assertNull(ObdParser.parseVin("NO DATA"))
    }

    @Test
    fun unitConversions() {
        assertEquals(100, ObdParser.formatSpeed(100, useMph = false))
        assertEquals(62, ObdParser.formatSpeed(100, useMph = true))
        assertEquals(90, ObdParser.formatTemp(90, useFahrenheit = false))
        assertEquals(194, ObdParser.formatTemp(90, useFahrenheit = true))
    }
}
