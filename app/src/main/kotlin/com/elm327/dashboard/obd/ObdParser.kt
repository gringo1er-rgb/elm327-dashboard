package com.elm327.dashboard.obd

import kotlin.math.roundToInt

/**
 * Pure-Kotlin OBD-II / ELM327 response parser.
 * Handles responses with or without spaces, multi-line frames, echoes, and common ELM error tokens.
 */
object ObdParser {

    private val ERROR_TOKENS = listOf(
        "NODATA",
        "UNABLETOCONNECT",
        "CANERROR",
        "BUSINIT",
        "STOPPED",
        "ERROR",
        "BUSBUSY",
        "FBERROR",
        "DATAERROR",
        "?",
    )

    /**
     * Strips whitespace, prompt characters, status banners and returns uppercase alphanumeric payload.
     */
    fun cleanRawResponse(raw: String): String {
        return raw
            .uppercase()
            .replace("SEARCHING...", "")
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .replace(" ", "")
            .trim()
    }

    fun isErrorResponse(raw: String): Boolean {
        val cleaned = cleanRawResponse(raw)
        if (cleaned.isEmpty()) return true
        return ERROR_TOKENS.any { token ->
            if (token == "?") cleaned == "?" else cleaned.contains(token)
        }
    }

    /**
     * Extracts payload data bytes following the expected Mode 01 response header ("41" + pidHex).
     */
    fun extractMode01Bytes(raw: String, pidHex: String, expectedByteCount: Int): List<Int>? {
        if (isErrorResponse(raw)) return null
        val cleaned = cleanRawResponse(raw)
        val header = "41${pidHex.uppercase()}"
        val idx = cleaned.indexOf(header)
        if (idx < 0) return null

        val dataStart = idx + header.length
        val neededChars = expectedByteCount * 2
        if (cleaned.length < dataStart + neededChars) return null

        val result = ArrayList<Int>(expectedByteCount)
        for (i in 0 until expectedByteCount) {
            val hexByte = cleaned.substring(dataStart + i * 2, dataStart + i * 2 + 2)
            val parsed = hexByte.toIntOrNull(16) ?: return null
            result.add(parsed)
        }
        return result
    }

    /** PID 010C: Engine RPM = ((A * 256) + B) / 4 */
    fun parseRpm(raw: String): Int? {
        val bytes = extractMode01Bytes(raw, "0C", 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 4
    }

    /** PID 010D: Vehicle Speed (km/h) = A */
    fun parseSpeedKmh(raw: String): Int? {
        val bytes = extractMode01Bytes(raw, "0D", 1) ?: return null
        return bytes[0]
    }

    /** PID 0105: Engine Coolant Temperature (°C) = A - 40 */
    fun parseCoolantTempC(raw: String): Int? {
        val bytes = extractMode01Bytes(raw, "05", 1) ?: return null
        return bytes[0] - 40
    }

    /** PID 0104: Calculated Engine Load (%) = A * 100 / 255 */
    fun parseEngineLoadPercent(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "04", 1) ?: return null
        return (bytes[0] * 100f) / 255f
    }

    /** PID 0111: Throttle Position (%) = A * 100 / 255 */
    fun parseThrottlePercent(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "11", 1) ?: return null
        return (bytes[0] * 100f) / 255f
    }

    /** PID 010F: Intake Air Temperature (°C) = A - 40 */
    fun parseIntakeAirTempC(raw: String): Int? {
        val bytes = extractMode01Bytes(raw, "0F", 1) ?: return null
        return bytes[0] - 40
    }

    /** PID 010B: Intake Manifold Absolute Pressure (kPa) = A */
    fun parseIntakeManifoldKpa(raw: String): Int? {
        val bytes = extractMode01Bytes(raw, "0B", 1) ?: return null
        return bytes[0]
    }

    /** PID 012F: Fuel Tank Level Input (%) = A * 100 / 255 */
    fun parseFuelLevelPercent(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "2F", 1) ?: return null
        return (bytes[0] * 100f) / 255f
    }

    /** PID 0110: MAF Air Flow Rate (g/s) = ((A * 256) + B) / 100 */
    fun parseMafGramsPerSec(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "10", 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 100f
    }

    /** PID 015C: Engine Oil Temperature (°C) = A - 40 */
    fun parseOilTempC(raw: String): Int? {
        val bytes = extractMode01Bytes(raw, "5C", 1) ?: return null
        return bytes[0] - 40
    }

    /** PID 0101: Monitor status -> Pair(milOn, dtcCount) */
    fun parseMonitorStatus(raw: String): Pair<Boolean, Int>? {
        val bytes = extractMode01Bytes(raw, "01", 4) ?: return null
        val a = bytes[0]
        val milOn = (a and 0x80) != 0
        val dtcCount = a and 0x7F
        return milOn to dtcCount
    }

    /** ELM327 ATRV command -> battery voltage, e.g. "14.2V" -> 14.2f */
    fun parseBatteryVoltage(raw: String): Float? {
        val match = Regex("""(\d{1,2}\.\d{1,2})""").find(raw) ?: return null
        val value = match.groupValues[1].toFloatOrNull() ?: return null
        return if (value in 5.0f..32.0f) value else null
    }

    /** ELM327 ATDP command -> human readable protocol name */
    fun parseProtocolName(raw: String): String {
        val cleaned = raw
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", "")
            .replace("AUTO,", "", ignoreCase = true)
            .trim()
        return if (cleaned.isBlank() || isErrorResponse(cleaned)) "OBD-II Auto" else cleaned
    }

    /**
     * Mode 03: Stored Diagnostic Trouble Codes (DTCs).
     * Response format: 43 [count on CAN optional or direct 2-byte pairs] A1 B1 A2 B2 ...
     */
    fun parseMode03Dtcs(raw: String): List<DtcInfo> {
        if (isErrorResponse(raw)) return emptyList()
        val cleaned = cleanRawResponse(raw)
        val idx = cleaned.indexOf("43")
        if (idx < 0) return emptyList()

        var payload = cleaned.substring(idx + 2)
        // On ISO 15765-4 CAN, the first byte after 43 is the DTC count when payload length is 2 + 4*N.
        if (payload.length >= 6 && payload.length % 4 == 2) {
            payload = payload.substring(2)
        }

        val codes = linkedSetOf<String>()
        var offset = 0
        while (offset + 4 <= payload.length) {
            val chunk = payload.substring(offset, offset + 4)
            offset += 4
            if (chunk == "0000") continue
            decodeDtcWord(chunk)?.let { codes.add(it) }
        }
        return codes.map { code -> DtcInfo(code = code, description = describeDtc(code)) }
    }

    fun decodeDtcWord(hex4: String): String? {
        if (hex4.length != 4) return null
        val firstNibble = hex4[0].digitToIntOrNull(16) ?: return null
        if (hex4.substring(1).any { it.digitToIntOrNull(16) == null }) return null

        val prefix = when ((firstNibble and 0x0C) shr 2) {
            0 -> 'P'
            1 -> 'C'
            2 -> 'B'
            else -> 'U'
        }
        val secondDigit = firstNibble and 0x03
        return "$prefix$secondDigit${hex4.substring(1)}"
    }

    /**
     * Estimates instantaneous fuel consumption (L/100 km) from MAF (g/s) and speed (km/h).
     * Assumes stoichiometric gasoline AFR (14.7) and density (745 g/L).
     */
    fun estimateConsumptionL100(mafGramsPerSec: Float?, speedKmh: Int): Float? {
        if (mafGramsPerSec == null || mafGramsPerSec <= 0.1f || speedKmh < 5) return null
        val litersPerHour = (mafGramsPerSec * 3600f) / (14.7f * 745f)
        val lPer100 = (litersPerHour / speedKmh.toFloat()) * 100f
        return lPer100.coerceIn(0.5f, 45.0f)
    }

    /**
     * Estimates engaged gear from RPM / speed ratio for a typical 6-speed passenger vehicle.
     */
    fun estimateGear(rpm: Int, speedKmh: Int): String {
        if (rpm < 400) return "OFF"
        if (speedKmh < 4) return "N"
        val ratio = rpm.toFloat() / speedKmh.toFloat()
        return when {
            ratio > 95f -> "1"
            ratio > 60f -> "2"
            ratio > 42f -> "3"
            ratio > 31f -> "4"
            ratio > 23f -> "5"
            else -> "6"
        }
    }

    fun formatSpeed(speedKmh: Int, useMph: Boolean): Int {
        return if (useMph) (speedKmh * 0.621371f).roundToInt() else speedKmh
    }

    fun formatTemp(tempC: Int, useFahrenheit: Boolean): Int {
        return if (useFahrenheit) ((tempC * 9f / 5f) + 32f).roundToInt() else tempC
    }

    fun describeDtc(code: String): String = COMMON_DTC_DESCRIPTIONS[code]
        ?: when (code.firstOrNull()) {
            'P' -> "Défaut groupe motopropulseur (moteur / transmission)"
            'C' -> "Défaut châssis (ABS / direction / suspension)"
            'B' -> "Défaut carrosserie (habitacle / confort)"
            'U' -> "Défaut réseau de communication (CAN / bus)"
            else -> "Code défaut OBD-II"
        }

    private val COMMON_DTC_DESCRIPTIONS = mapOf(
        "P0100" to "Circuit débitmètre d'air massique (MAF)",
        "P0101" to "Plage / performance du débitmètre d'air (MAF)",
        "P0105" to "Circuit capteur de pression absolue (MAP)",
        "P0110" to "Circuit sonde température air admission (IAT)",
        "P0115" to "Circuit sonde température liquide refroidissement",
        "P0120" to "Circuit capteur position papillon (TPS)",
        "P0128" to "Thermostat : température liquide inférieure au seuil",
        "P0130" to "Sonde lambda (O2) banc 1 capteur 1",
        "P0171" to "Mélange air/carburant trop pauvre (banc 1)",
        "P0172" to "Mélange air/carburant trop riche (banc 1)",
        "P0299" to "Sous-alimentation turbo / compresseur",
        "P0300" to "Ratés d'allumage aléatoires / multiples détectés",
        "P0301" to "Ratés d'allumage cylindre 1",
        "P0302" to "Ratés d'allumage cylindre 2",
        "P0303" to "Ratés d'allumage cylindre 3",
        "P0304" to "Ratés d'allumage cylindre 4",
        "P0335" to "Circuit capteur position vilebrequin",
        "P0340" to "Circuit capteur position arbre à cames",
        "P0401" to "Débit EGR insuffisant",
        "P0420" to "Efficacité catalyseur inférieure au seuil (banc 1)",
        "P0442" to "Petite fuite système évaporation carburant (EVAP)",
        "P0455" to "Fuite importante système EVAP",
        "P0500" to "Capteur de vitesse véhicule (VSS)",
        "P0562" to "Tension système électrique trop basse",
        "U0100" to "Perte de communication avec le calculateur moteur (ECM)",
    )
}
