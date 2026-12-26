package com.elm327.dashboard.obd

import kotlin.math.roundToInt

/**
 * Pure-Kotlin OBD-II / ELM327 response parser & Speed-Density fuel calculator.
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

    /**
     * Decodes a 4-byte OBD-II supported-PID bitmask (e.g. PID 00, 20, 40) into a set of full
     * Mode 01 command strings such as "010C", "0111", "0145".
     */
    fun parseSupportedPids(raw: String, basePidHex: String): Set<String> {
        val bytes = extractMode01Bytes(raw, basePidHex, 4) ?: return emptySet()
        val base = basePidHex.toIntOrNull(16) ?: return emptySet()
        val mask = (bytes[0].toLong() shl 24) or
            (bytes[1].toLong() shl 16) or
            (bytes[2].toLong() shl 8) or
            bytes[3].toLong()

        val supported = mutableSetOf<String>()
        for (bit in 1..32) {
            val shift = 32 - bit
            if (((mask ushr shift) and 1L) != 0L) {
                val pidNum = base + bit
                supported.add(String.format("01%02X", pidNum))
            }
        }
        return supported
    }

    /** Generic 1-byte percentage PID (A * 100 / 255), e.g. 04, 11, 2F, 45, 47, 49, 4A, 5A. */
    fun parsePercentPid(raw: String, pidHex: String): Float? {
        val bytes = extractMode01Bytes(raw, pidHex, 1) ?: return null
        return (bytes[0] * 100f) / 255f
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
    fun parseEngineLoadPercent(raw: String): Float? = parsePercentPid(raw, "04")

    /** PID 0111 (or fallback 0145/0147/0149/014A/015A): Throttle / Accelerator Pedal Position (%) */
    fun parseThrottlePercent(raw: String, pidHex: String = "11"): Float? = parsePercentPid(raw, pidHex)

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
    fun parseFuelLevelPercent(raw: String): Float? = parsePercentPid(raw, "2F")

    /** PID 0110: MAF Air Flow Rate (g/s) = ((A * 256) + B) / 100 */
    fun parseMafGramsPerSec(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "10", 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 100f
    }

    /** PID 015E: Direct ECU Engine Fuel Rate (L/h) = ((A * 256) + B) / 20 */
    fun parseFuelRateLPerHour(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "5E", 2) ?: return null
        return ((bytes[0] * 256) + bytes[1]) / 20f
    }

    /** PID 0142: Control Module Voltage (V) = ((A * 256) + B) / 1000 */
    fun parseControlModuleVoltage(raw: String): Float? {
        val bytes = extractMode01Bytes(raw, "42", 2) ?: return null
        val v = ((bytes[0] * 256) + bytes[1]) / 1000f
        return if (v in 5.0f..32.0f) v else null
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
     * Mode 09 PID 02: Parses a 17-character Vehicle Identification Number (VIN) from either:
     * - ISO 15765-4 CAN ISO-TP multi-frame responses (e.g., "014\r0:490201...\r1:...\r2:...")
     * - KWP2000 / ISO 9141-2 multi-line responses ("49 02 01 00 00 00 XX\r49 02 02 ...")
     */
    fun parseVin(raw: String): String? {
        if (isErrorResponse(raw)) return null
        val lines = raw
            .uppercase()
            .replace("SEARCHING...", "")
            .replace(">", "")
            .split('\r', '\n')
            .map { it.replace(" ", "").trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) return null

        // Case 1: KWP2000 / ISO 9141-2 (multiple lines each starting with or containing 4902 + frame index)
        val kwpLines = lines.mapNotNull { line ->
            val idx = line.indexOf("4902")
            if (idx >= 0 && line.length >= idx + 8) line.substring(idx + 6) else null
        }
        if (kwpLines.size >= 4) {
            val vin = hexToVinString(kwpLines.joinToString(""))
            if (vin != null) return vin
        }

        // Case 2: CAN ISO-TP (optional length line like "014", then "0:490201...", "1:...", "2:...")
        val canHex = buildString {
            for (line in lines) {
                // Skip pure ISO-TP total-length line (3 hex digits such as "014")
                if (line.length == 3 && line.all { it.isDigit() || it in 'A'..'F' }) continue
                val colonIdx = line.indexOf(':')
                val content = if (colonIdx in 1..2) line.substring(colonIdx + 1) else line
                append(content)
            }
        }

        val headerIdx = canHex.indexOf("4902")
        if (headerIdx < 0) return null

        var payload = canHex.substring(headerIdx + 4)
        // Skip the message-count byte (commonly "01") right after 4902
        if (payload.startsWith("01") && payload.length >= 36) {
            payload = payload.substring(2)
        }
        return hexToVinString(payload)
    }

    private fun hexToVinString(hex: String): String? {
        val sb = StringBuilder()
        var i = 0
        while (i + 2 <= hex.length) {
            val byteVal = hex.substring(i, i + 2).toIntOrNull(16)
            i += 2
            if (byteVal == null || byteVal == 0) continue
            val ch = byteVal.toChar()
            if (ch in '0'..'9' || ch in 'A'..'Z') {
                sb.append(ch)
                if (sb.length == 17) break
            }
        }
        val candidate = sb.toString()
        if (candidate.length != 17) return null
        // Reject placeholder / blank VINs (all zeros or single repeated char)
        if (candidate.toSet().size <= 1) return null
        return candidate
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
     * Estimates Mass Air Flow (g/s) using the Ideal Gas Law Speed-Density equation
     * for vehicles without a MAF sensor (e.g., Renault Twingo 2, Nissan Note 2).
     *
     * MAF (g/s) = (RPM * MAP_kPa / (IAT_K * 120)) * (VE / 100) * displacementL * (28.97 / 8.314)
     */
    fun estimateMafFromMap(
        rpm: Int,
        mapKpa: Int,
        intakeAirTempC: Int = 25,
        displacementLiters: Float = 1.2f,
        volumetricEfficiencyPercent: Int = 80,
    ): Float? {
        if (rpm < 300 || mapKpa <= 5 || displacementLiters <= 0.2f) return null
        val tempKelvin = (intakeAirTempC + 273.15f).coerceAtLeast(220f)
        val imap = (rpm.toFloat() * mapKpa.toFloat()) / tempKelvin
        val ve = (volumetricEfficiencyPercent.coerceIn(40, 120)) / 100f
        val maf = (imap / 120f) * ve * displacementLiters * (28.97f / 8.314f)
        return maf.coerceIn(0.4f, 350f)
    }

    data class FuelFlowEstimate(
        val litersPerHour: Float,
        val litersPer100Km: Float?,
        val source: String,
    )

    /**
     * Computes instantaneous fuel flow (L/h) and consumption (L/100 km) using the best available source:
     * 1. Direct ECU fuel rate (PID 015E)
     * 2. MAF sensor (PID 0110)
     * 3. Speed-Density from MAP (010B) + IAT (010F) + RPM (010C)
     * 4. Load-based approximation from Engine Load (0104) + RPM (010C)
     */
    fun estimateFuelFlow(
        rpm: Int,
        speedKmh: Int,
        directFuelRateLPerHour: Float?,
        mafGramsPerSec: Float?,
        mapKpa: Int?,
        intakeAirTempC: Int?,
        engineLoadPercent: Float?,
        displacementLiters: Float = 1.2f,
        fuelType: FuelType = FuelType.PETROL,
        volumetricEfficiencyPercent: Int = 80,
    ): FuelFlowEstimate? {
        if (rpm < 350) return null

        val (litersPerHour, source) = when {
            directFuelRateLPerHour != null && directFuelRateLPerHour >= 0f -> {
                directFuelRateLPerHour to "ECU (015E)"
            }
            mafGramsPerSec != null && mafGramsPerSec > 0.1f -> {
                val lph = mafToLitersPerHour(mafGramsPerSec, fuelType, engineLoadPercent)
                lph to "MAF (0110)"
            }
            mapKpa != null && mapKpa > 5 -> {
                val estMaf = estimateMafFromMap(
                    rpm = rpm,
                    mapKpa = mapKpa,
                    intakeAirTempC = intakeAirTempC ?: 25,
                    displacementLiters = displacementLiters,
                    volumetricEfficiencyPercent = volumetricEfficiencyPercent,
                ) ?: return null
                val lph = mafToLitersPerHour(estMaf, fuelType, engineLoadPercent)
                lph to "MAP Speed-Density"
            }
            engineLoadPercent != null -> {
                val approxMap = (24f + (engineLoadPercent.coerceIn(0f, 100f) / 100f) * 76f).roundToInt()
                val estMaf = estimateMafFromMap(
                    rpm = rpm,
                    mapKpa = approxMap,
                    intakeAirTempC = intakeAirTempC ?: 25,
                    displacementLiters = displacementLiters,
                    volumetricEfficiencyPercent = volumetricEfficiencyPercent,
                ) ?: return null
                val lph = mafToLitersPerHour(estMaf, fuelType, engineLoadPercent)
                lph to "Charge + Régime"
            }
            else -> return null
        }

        val clampedLph = litersPerHour.coerceIn(0.2f, 65.0f)
        val lPer100 = if (speedKmh >= 5) {
            ((clampedLph / speedKmh.toFloat()) * 100f).coerceIn(0.5f, 45.0f)
        } else {
            null
        }
        return FuelFlowEstimate(
            litersPerHour = clampedLph,
            litersPer100Km = lPer100,
            source = source,
        )
    }

    private fun mafToLitersPerHour(
        mafGramsPerSec: Float,
        fuelType: FuelType,
        engineLoadPercent: Float?,
    ): Float {
        // Diesels run lean at partial load (AFR ranges from ~45:1 at idle to ~18:1 at full load).
        val effectiveAfr = if (fuelType == FuelType.DIESEL) {
            val load = (engineLoadPercent ?: 45f).coerceIn(10f, 100f) / 100f
            42f - (load * 24f)
        } else {
            fuelType.stoichiometricAfr
        }
        return (mafGramsPerSec * 3600f) / (effectiveAfr * fuelType.densityGramsPerLiter)
    }

    /**
     * Backward-compatible convenience helper for MAF-only instantaneous consumption (L/100 km).
     */
    fun estimateConsumptionL100(mafGramsPerSec: Float?, speedKmh: Int): Float? {
        if (mafGramsPerSec == null || mafGramsPerSec <= 0.1f || speedKmh < 5) return null
        val litersPerHour = (mafGramsPerSec * 3600f) / (FuelType.PETROL.stoichiometricAfr * FuelType.PETROL.densityGramsPerLiter)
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
