package com.elm327.dashboard.obd

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Realistic driving-cycle simulator so the user can test and showcase the dashboard
 * without being connected to a vehicle.
 */
class ObdSimulator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _telemetry = MutableStateFlow(ObdTelemetry())
    val telemetry: StateFlow<ObdTelemetry> = _telemetry.asStateFlow()

    private var job: Job? = null
    private var tripDistanceKm = 0.0
    private var tripFuelLiters = 0.0
    private var maxSpeed = 0
    private var maxRpm = 0
    private var startTimeMs = 0L

    // Gear ratios tuned for a sporty 6-speed gearbox (RPM per km/h)
    private val gearRatios = floatArrayOf(128f, 76f, 52f, 38f, 29f, 23f)

    fun start() {
        stop()
        startTimeMs = System.currentTimeMillis()
        tripDistanceKm = 0.0
        tripFuelLiters = 0.0
        maxSpeed = 0
        maxRpm = 0

        job = scope.launch {
            var speed = 0f
            var rpm = 850f
            var gear = 0 // 0 = N, 1..6
            var coolant = 68f
            var fuel = 74f
            var t = 0f
            val dt = 0.05f // 20 Hz smooth updates

            while (isActive) {
                t += dt
                val phase = t % 34f

                val targetThrottle = when {
                    phase < 2.2f -> 0f           // Idle at traffic light
                    phase < 10.5f -> 82f         // Spirited acceleration 0 -> 135 km/h
                    phase < 16.0f -> 34f         // Highway cruise ~130 km/h
                    phase < 20.5f -> 95f         // Overtaking pull -> ~185 km/h (near redline!)
                    phase < 27.0f -> 8f          // Deceleration / engine braking
                    phase < 31.0f -> 45f         // City cruising ~60 km/h
                    else -> 0f                   // Coming to a stop
                }

                // Speed dynamics
                val drag = 0.00048f * speed * speed + 0.03f * speed
                val accel = if (targetThrottle > 12f) {
                    (targetThrottle / 100f) * 26f - drag
                } else {
                    -18f - drag
                }
                speed = (speed + accel * dt).coerceIn(0f, 215f)

                // Automatic gear selection with shift-point hysteresis
                if (speed < 3f) {
                    gear = 0
                } else {
                    if (gear == 0) gear = 1
                    val expectedRpm = speed * gearRatios[gear - 1]
                    val upshiftRpm = if (targetThrottle > 75f) 6650f else 3300f
                    val downshiftRpm = if (targetThrottle > 75f) 3800f else 1750f

                    if (expectedRpm > upshiftRpm && gear < 6) {
                        gear++
                    } else if (expectedRpm < downshiftRpm && gear > 1) {
                        gear--
                    }
                }

                val targetRpm = if (gear == 0) {
                    840f + sin(t * 7f) * 22f
                } else {
                    (speed * gearRatios[gear - 1]).coerceIn(850f, 7450f)
                }
                rpm += (targetRpm - rpm) * 0.28f

                // Thermal & secondary telemetry
                coolant = (coolant + (91f - coolant) * 0.008f).coerceIn(65f, 96f)
                fuel = (fuel - 0.0005f).coerceAtLeast(12f)

                val load = (16f + targetThrottle * 0.78f + (rpm / 8000f) * 14f).coerceIn(12f, 99f)
                val mapKpa = (32f + (targetThrottle / 100f) * 178f).roundToInt().coerceIn(28, 225)
                val maf = ((rpm / 1000f) * (mapKpa / 101f) * 7.8f).coerceIn(2.2f, 165f)
                val battery = (14.15f + sin(t * 0.6f) * 0.12f)
                val intakeAir = (26 + sin(t * 0.25f) * 3f).roundToInt()
                val oilTemp = (coolant + 7f + (rpm / 7500f) * 8f).roundToInt()

                val speedInt = speed.roundToInt()
                val rpmInt = rpm.roundToInt()
                val fuelFlow = ObdParser.estimateFuelFlow(
                    rpm = rpmInt,
                    speedKmh = speedInt,
                    directFuelRateLPerHour = null,
                    mafGramsPerSec = maf,
                    mapKpa = mapKpa,
                    intakeAirTempC = intakeAir,
                    engineLoadPercent = load,
                )

                tripDistanceKm += (speed / 3600.0) * dt
                if (fuelFlow != null) {
                    tripFuelLiters += (fuelFlow.litersPerHour / 3600.0) * dt
                }
                val avgL100 = if (tripDistanceKm >= 0.05 && tripFuelLiters > 0.001) {
                    ((tripFuelLiters / tripDistanceKm) * 100.0).toFloat().coerceIn(0.5f, 45.0f)
                } else {
                    null
                }
                maxSpeed = maxOf(maxSpeed, speedInt)
                maxRpm = maxOf(maxRpm, rpmInt)

                val elapsed = (System.currentTimeMillis() - startTimeMs) / 1000L

                _telemetry.value = ObdTelemetry(
                    rpm = rpmInt,
                    speedKmh = speedInt,
                    coolantTempC = coolant.roundToInt(),
                    engineLoadPercent = load,
                    throttlePercent = targetThrottle,
                    throttleLabel = "Papillon",
                    intakeAirTempC = intakeAir,
                    intakeManifoldKpa = mapKpa,
                    fuelLevelPercent = fuel,
                    fuelLevelIsEstimated = false,
                    batteryVoltage = battery,
                    mafGramsPerSec = maf,
                    oilTempC = oilTemp,
                    estimatedGear = if (gear == 0) "N" else gear.toString(),
                    instantConsumptionL100 = fuelFlow?.litersPer100Km,
                    instantFuelRateLPerHour = fuelFlow?.litersPerHour,
                    averageConsumptionL100 = avgL100,
                    tripFuelLiters = tripFuelLiters,
                    consumptionSource = "Simulation",
                    dtcCount = 0,
                    milOn = false,
                    dtcCodes = emptyList(),
                    protocolName = "Mode Démo · Simulation CAN 500 kbps",
                    pollingHz = 20.0f,
                    tripDistanceKm = tripDistanceKm,
                    maxSpeedKmh = maxSpeed,
                    maxRpm = maxRpm,
                    tripElapsedSeconds = elapsed,
                    lastUpdatedMs = System.currentTimeMillis(),
                )

                delay((dt * 1000).toLong())
            }
        }
    }

    fun resetTripStats() {
        tripDistanceKm = 0.0
        tripFuelLiters = 0.0
        maxSpeed = 0
        maxRpm = 0
        startTimeMs = System.currentTimeMillis()
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
