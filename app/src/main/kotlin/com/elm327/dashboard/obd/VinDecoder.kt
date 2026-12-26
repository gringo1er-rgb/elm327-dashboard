package com.elm327.dashboard.obd

/**
 * 100% offline VIN (ISO 3779) manufacturer (WMI) & model year decoder.
 * Zero internet access required.
 */
object VinDecoder {

    data class DecodedVin(
        val vin: String,
        val manufacturer: String?,
        val suggestedName: String,
    )

    fun decode(vin: String): DecodedVin {
        val normalized = vin.trim().uppercase()
        val wmi3 = normalized.take(3)
        val wmi2 = normalized.take(2)
        val manufacturer = WMI_3[wmi3] ?: WMI_2[wmi2]
        val suffix = normalized.takeLast(4)
        val suggestedName = if (manufacturer != null) {
            "$manufacturer ($suffix)"
        } else {
            "Véhicule ($suffix)"
        }
        return DecodedVin(
            vin = normalized,
            manufacturer = manufacturer,
            suggestedName = suggestedName,
        )
    }

    private val WMI_3 = mapOf(
        // Renault / Dacia / Alpine
        "VF1" to "Renault",
        "VF2" to "Renault",
        "VF6" to "Renault",
        "VMK" to "Renault",
        "UU1" to "Dacia",
        "VF8" to "Matra / Renault",
        // Nissan / Infiniti
        "SJN" to "Nissan",
        "JN1" to "Nissan",
        "JN3" to "Nissan",
        "JN6" to "Nissan",
        "JN8" to "Nissan",
        "VSK" to "Nissan",
        "VNV" to "Nissan",
        "MDH" to "Nissan",
        "1N4" to "Nissan",
        "1N6" to "Nissan",
        "3N1" to "Nissan",
        "5N1" to "Nissan",
        // PSA / Stellantis France
        "VF3" to "Peugeot",
        "VR3" to "Peugeot",
        "VF7" to "Citroën",
        "VR7" to "Citroën",
        "VR1" to "DS Automobiles",
        // German brands
        "WVW" to "Volkswagen",
        "WVG" to "Volkswagen",
        "WV1" to "Volkswagen",
        "WV2" to "Volkswagen",
        "3VW" to "Volkswagen",
        "WAU" to "Audi",
        "WUA" to "Audi",
        "TRU" to "Audi",
        "WBA" to "BMW",
        "WBS" to "BMW",
        "WBY" to "BMW",
        "WMW" to "MINI",
        "WDB" to "Mercedes-Benz",
        "WDD" to "Mercedes-Benz",
        "WDC" to "Mercedes-Benz",
        "W1K" to "Mercedes-Benz",
        "W1N" to "Mercedes-Benz",
        "WME" to "Smart",
        "W0L" to "Opel",
        "W0V" to "Opel",
        "VXK" to "Opel",
        "WP0" to "Porsche",
        "WP1" to "Porsche",
        "VSS" to "SEAT",
        "TMB" to "Škoda",
        // Ford
        "WF0" to "Ford",
        "1FA" to "Ford",
        "1FM" to "Ford",
        "1FT" to "Ford",
        "3FA" to "Ford",
        // Italian brands
        "ZFA" to "Fiat",
        "ZFC" to "Fiat",
        "ZAR" to "Alfa Romeo",
        "ZLA" to "Lancia",
        "ZAM" to "Maserati",
        "ZFF" to "Ferrari",
        "ZHW" to "Lamborghini",
        // Japanese brands
        "SB1" to "Toyota",
        "VNK" to "Toyota",
        "NMT" to "Toyota",
        "JT1" to "Toyota",
        "JTD" to "Toyota",
        "JTE" to "Toyota",
        "JTM" to "Toyota",
        "JTN" to "Toyota",
        "JTH" to "Lexus",
        "JHM" to "Honda",
        "SHH" to "Honda",
        "SHS" to "Honda",
        "JMZ" to "Mazda",
        "JM1" to "Mazda",
        "JF1" to "Subaru",
        "JF2" to "Subaru",
        "JS1" to "Suzuki",
        "JS2" to "Suzuki",
        "TSM" to "Suzuki",
        "JMB" to "Mitsubishi",
        // Korean brands
        "KMH" to "Hyundai",
        "KM8" to "Hyundai",
        "TMA" to "Hyundai",
        "NLH" to "Hyundai",
        "KNA" to "Kia",
        "KND" to "Kia",
        "U5Y" to "Kia",
        // Swedish / British / American / EV
        "YV1" to "Volvo",
        "YV4" to "Volvo",
        "SAL" to "Land Rover",
        "SAJ" to "Jaguar",
        "5YJ" to "Tesla",
        "7SA" to "Tesla",
        "LRW" to "Tesla",
        "XP7" to "Tesla",
        "1C4" to "Jeep",
        "1J4" to "Jeep",
        "ZAC" to "Jeep",
        "1G1" to "Chevrolet",
        "KL1" to "Chevrolet",
    )

    private val WMI_2 = mapOf(
        "VF" to "France",
        "JN" to "Nissan",
        "JT" to "Toyota",
        "JM" to "Mazda",
        "WV" to "Volkswagen",
        "WB" to "BMW",
        "WD" to "Mercedes-Benz",
        "WF" to "Ford",
        "ZF" to "Fiat",
        "KM" to "Hyundai",
        "KN" to "Kia",
        "YV" to "Volvo",
    )
}
