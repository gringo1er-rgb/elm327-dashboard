package com.elm327.dashboard.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Bluetooth Classic SPP (RFCOMM) client for ELM327 v1.5 / v2.1 OBD-II adapters.
 * Supports offline VIN detection (Mode 09 PID 02), automatic PID discovery (0100/0120/0140),
 * multi-PID throttle/pedal fallbacks, and Speed-Density fuel consumption when MAF is absent.
 */
class Elm327BluetoothClient(
    private val context: Context,
    private val settingsProvider: () -> DashboardSettings = { DashboardSettings() },
    private val onVinDetected: (String) -> Unit = {},
    private val onFuelConsumed: (Double) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _telemetry = MutableStateFlow(ObdTelemetry())
    val telemetry: StateFlow<ObdTelemetry> = _telemetry.asStateFlow()

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var connectionJob: Job? = null

    private val unsupportedPidMisses = mutableMapOf<String, Int>()
    private val disabledPids = mutableSetOf<String>()
    private val supportedPids = mutableSetOf<String>()
    private var detectedVin: String? = null

    private data class ThrottleCandidate(val cmd: String, val pidHex: String, val label: String)

    private val throttleCandidates = listOf(
        ThrottleCandidate("0111", "11", "Papillon"),
        ThrottleCandidate("0145", "45", "Papillon"),
        ThrottleCandidate("0147", "47", "Papillon"),
        ThrottleCandidate("0149", "49", "Accélérateur"),
        ThrottleCandidate("015A", "5A", "Accélérateur"),
        ThrottleCandidate("014A", "4A", "Accélérateur"),
    )

    private var activeThrottleCandidate: ThrottleCandidate? = null

    private val bluetoothAdapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun isBluetoothAvailable(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<BluetoothDeviceInfo> {
        val adapter = bluetoothAdapter ?: return emptyList()
        return try {
            adapter.bondedDevices
                .orEmpty()
                .map { device ->
                    val name = device.name?.takeIf { it.isNotBlank() } ?: "Appareil Bluetooth"
                    BluetoothDeviceInfo(
                        name = name,
                        address = device.address,
                        isPaired = true,
                        isLikelyObd = isLikelyObdName(name),
                    )
                }
                .sortedWith(
                    compareByDescending<BluetoothDeviceInfo> { it.isLikelyObd }
                        .thenBy { it.name.lowercase() }
                )
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, displayName: String? = null) {
        disconnect()
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _connectionState.value = ConnectionState.Error("Bluetooth indisponible sur cet appareil")
            return
        }
        if (!adapter.isEnabled) {
            _connectionState.value = ConnectionState.Error("Veuillez activer le Bluetooth")
            return
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            _connectionState.value = ConnectionState.Error("Adresse Bluetooth invalide")
            return
        }

        val resolvedName = displayName ?: try {
            device.name?.takeIf { it.isNotBlank() } ?: address
        } catch (_: SecurityException) {
            address
        }

        connectionJob = scope.launch {
            unsupportedPidMisses.clear()
            disabledPids.clear()
            supportedPids.clear()
            activeThrottleCandidate = null
            detectedVin = null
            _telemetry.value = ObdTelemetry()
            _connectionState.value = ConnectionState.Connecting(resolvedName)

            try {
                try {
                    adapter.cancelDiscovery()
                } catch (_: SecurityException) {
                    // Best effort; ignore if scan permission was not granted.
                }

                val btSocket = openRfcommSocket(device)
                socket = btSocket
                inputStream = btSocket.inputStream
                outputStream = btSocket.outputStream

                val protocol = initializeElm327(resolvedName)
                detectedVin?.let { onVinDetected(it) }

                _connectionState.value = ConnectionState.Connected(resolvedName, protocol)
                _telemetry.update {
                    it.copy(
                        protocolName = protocol,
                        detectedVin = detectedVin,
                        supportedPids = supportedPids.toSet(),
                        activeThrottlePid = activeThrottleCandidate?.cmd,
                        throttleLabel = activeThrottleCandidate?.label ?: "Papillon",
                        throttleSupported = activeThrottleCandidate != null,
                        lastUpdatedMs = System.currentTimeMillis(),
                    )
                }

                runPollingLoop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                closeSocketQuietly()
                _connectionState.value = ConnectionState.Error("Permission Bluetooth refusée")
            } catch (e: IOException) {
                closeSocketQuietly()
                _connectionState.value = ConnectionState.Error(
                    "Connexion impossible à $resolvedName. Vérifiez que le contact est mis et l'ELM327 branché."
                )
            } catch (e: Exception) {
                closeSocketQuietly()
                _connectionState.value = ConnectionState.Error(e.message ?: "Erreur ELM327 inattendue")
            }
        }
    }

    fun disconnect() {
        connectionJob?.cancel()
        connectionJob = null
        closeSocketQuietly()
        if (_connectionState.value !is ConnectionState.DemoMode) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    fun resetTripStats() {
        _telemetry.update {
            it.copy(
                tripDistanceKm = 0.0,
                tripFuelLiters = 0.0,
                averageConsumptionL100 = null,
                maxSpeedKmh = 0,
                maxRpm = 0,
                tripElapsedSeconds = 0L,
            )
        }
    }

    suspend fun readDtcCodes(): Result<List<DtcInfo>> = withContext(Dispatchers.IO) {
        if (socket?.isConnected != true) {
            return@withContext Result.failure(IllegalStateException("Non connecté à l'ELM327"))
        }
        try {
            val raw = ioMutex.withLock { sendCommandLocked("03", timeoutMs = 4500L) }
            val dtcs = ObdParser.parseMode03Dtcs(raw)
            _telemetry.update { it.copy(dtcCodes = dtcs, dtcCount = dtcs.size) }
            Result.success(dtcs)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearDtcCodes(): Result<Unit> = withContext(Dispatchers.IO) {
        if (socket?.isConnected != true) {
            return@withContext Result.failure(IllegalStateException("Non connecté à l'ELM327"))
        }
        try {
            ioMutex.withLock { sendCommandLocked("04", timeoutMs = 4500L) }
            _telemetry.update { it.copy(dtcCodes = emptyList(), dtcCount = 0, milOn = false) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun openRfcommSocket(device: BluetoothDevice): BluetoothSocket {
        // 1. Standard secure RFCOMM SPP socket
        try {
            val secure = device.createRfcommSocketToServiceRecord(SPP_UUID)
            secure.connect()
            return secure
        } catch (_: IOException) {
            // Fall through to insecure RFCOMM (very common on ELM327 v1.5/v2.1 dongles)
        }

        // 2. Insecure RFCOMM SPP socket
        val insecure = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
        insecure.connect()
        return insecure
    }

    private suspend fun initializeElm327(deviceName: String): String = ioMutex.withLock {
        _connectionState.value = ConnectionState.Initializing(deviceName, "Réinitialisation ELM327 (ATZ)…")
        sendCommandLocked("ATZ", timeoutMs = 3000L)
        delay(250L)

        _connectionState.value = ConnectionState.Initializing(deviceName, "Configuration du protocole…")
        sendCommandLocked("ATE0", timeoutMs = 1500L) // Echo off
        sendCommandLocked("ATL0", timeoutMs = 1500L) // Linefeeds off
        sendCommandLocked("ATS0", timeoutMs = 1500L) // Spaces off
        sendCommandLocked("ATH0", timeoutMs = 1500L) // Headers off
        sendCommandLocked("ATAT1", timeoutMs = 1500L) // Adaptive timing auto 1
        sendCommandLocked("ATSP0", timeoutMs = 1500L) // Auto protocol detection

        _connectionState.value = ConnectionState.Initializing(deviceName, "Détection des capteurs véhicule…")
        val raw00 = sendCommandLocked("0100", timeoutMs = 6000L)
        supportedPids.addAll(ObdParser.parseSupportedPids(raw00, "00"))

        if ("0120" in supportedPids || supportedPids.isEmpty()) {
            val raw20 = sendCommandLocked("0120", timeoutMs = 2000L)
            supportedPids.addAll(ObdParser.parseSupportedPids(raw20, "20"))
        }
        if ("0140" in supportedPids || supportedPids.isEmpty()) {
            val raw40 = sendCommandLocked("0140", timeoutMs = 2000L)
            supportedPids.addAll(ObdParser.parseSupportedPids(raw40, "40"))
        }

        // Offline vehicle identification via Mode 09 PID 02 (VIN)
        _connectionState.value = ConnectionState.Initializing(deviceName, "Identification du véhicule (VIN)…")
        val rawVin = sendCommandLocked("0902", timeoutMs = 3000L)
        detectedVin = ObdParser.parseVin(rawVin)

        // Probe the best working throttle/accelerator PID right away (handles Twingo 2, Note 2, diesels, etc.)
        activeThrottleCandidate = probeBestThrottleCandidateLocked()

        val protoRaw = sendCommandLocked("ATDP", timeoutMs = 1500L)
        ObdParser.parseProtocolName(protoRaw)
    }

    private suspend fun probeBestThrottleCandidateLocked(): ThrottleCandidate? {
        val ordered = if (supportedPids.isNotEmpty()) {
            throttleCandidates.sortedByDescending { it.cmd in supportedPids }
        } else {
            throttleCandidates
        }
        for (candidate in ordered) {
            val raw = sendCommandLocked(candidate.cmd, timeoutMs = 1200L)
            if (ObdParser.parseThrottlePercent(raw, candidate.pidHex) != null) {
                return candidate
            }
        }
        return null
    }

    private fun isPidWorthQuerying(cmd: String): Boolean {
        if (cmd in disabledPids) return false
        if (supportedPids.isNotEmpty() && cmd !in supportedPids) {
            return false
        }
        return true
    }

    private suspend fun runPollingLoop() {
        var cycle = 0L
        var lastCycleStartMs = System.currentTimeMillis()
        val sessionStartMs = lastCycleStartMs
        var smoothedHz = 0f
        var pendingFuelPersistLiters = 0.0

        while (currentCoroutineContext().isActive && socket?.isConnected == true) {
            val nowMs = System.currentTimeMillis()
            val dtSec = ((nowMs - lastCycleStartMs).coerceAtLeast(1L).coerceAtMost(5000L)) / 1000.0
            lastCycleStartMs = nowMs

            // Fast tier (every cycle): RPM + Speed for smooth needles
            val rpm = queryPid("010C") { ObdParser.parseRpm(it) }
            val speed = queryPid("010D") { ObdParser.parseSpeedKmh(it) }

            // Medium tier (every 3 cycles): Load, Throttle/Pedal, MAP/Boost, MAF, Direct Fuel Rate
            var load: Float? = null
            var throttle: Float? = null
            var mapKpa: Int? = null
            var maf: Float? = null
            var directFuelRate: Float? = null
            if (cycle % 3L == 0L) {
                if (isPidWorthQuerying("0104")) {
                    load = queryPid("0104") { ObdParser.parseEngineLoadPercent(it) }
                }
                val throttleCand = activeThrottleCandidate
                if (throttleCand != null) {
                    throttle = queryPid(throttleCand.cmd) { ObdParser.parseThrottlePercent(it, throttleCand.pidHex) }
                }
                if (isPidWorthQuerying("010B")) {
                    mapKpa = queryPid("010B") { ObdParser.parseIntakeManifoldKpa(it) }
                }
                if (isPidWorthQuerying("0110")) {
                    maf = queryPid("0110") { ObdParser.parseMafGramsPerSec(it) }
                }
                if (isPidWorthQuerying("015E")) {
                    directFuelRate = queryPid("015E") { ObdParser.parseFuelRateLPerHour(it) }
                }
            }

            // Slow tier (every 12 cycles): Coolant, Intake Temp, Fuel, Battery, Oil, MIL/DTC count
            var coolant: Int? = null
            var intakeTemp: Int? = null
            var ecuFuel: Float? = null
            var voltage: Float? = null
            var oilTemp: Int? = null
            var monitorStatus: Pair<Boolean, Int>? = null
            if (cycle % 12L == 0L) {
                if (isPidWorthQuerying("0105")) {
                    coolant = queryPid("0105") { ObdParser.parseCoolantTempC(it) }
                }
                if (isPidWorthQuerying("010F")) {
                    intakeTemp = queryPid("010F") { ObdParser.parseIntakeAirTempC(it) }
                }
                if (isPidWorthQuerying("012F")) {
                    ecuFuel = queryPid("012F") { ObdParser.parseFuelLevelPercent(it) }
                }
                voltage = queryRaw("ATRV") { ObdParser.parseBatteryVoltage(it) }
                if (voltage == null && isPidWorthQuerying("0142")) {
                    voltage = queryPid("0142") { ObdParser.parseControlModuleVoltage(it) }
                }
                if (isPidWorthQuerying("015C")) {
                    oilTemp = queryPid("015C") { ObdParser.parseOilTempC(it) }
                }
                if (isPidWorthQuerying("0101")) {
                    monitorStatus = queryPid("0101") { ObdParser.parseMonitorStatus(it) }
                }
            }

            val cycleElapsedSec = ((System.currentTimeMillis() - nowMs).coerceAtLeast(1L)) / 1000f
            val instantHz = 1f / cycleElapsedSec
            smoothedHz = if (smoothedHz == 0f) instantHz else smoothedHz * 0.7f + instantHz * 0.3f

            val settings = settingsProvider()
            var fuelDeltaThisCycle = 0.0

            _telemetry.update { prev ->
                val newRpm = rpm ?: prev.rpm
                val newSpeed = speed ?: prev.speedKmh
                val newMaf = maf ?: prev.mafGramsPerSec
                val newMap = mapKpa ?: prev.intakeManifoldKpa
                val newIat = intakeTemp ?: prev.intakeAirTempC
                val newLoad = load ?: prev.engineLoadPercent
                val distanceDeltaKm = (newSpeed / 3600.0) * dtSec

                val fuelEstimate = ObdParser.estimateFuelFlow(
                    rpm = newRpm,
                    speedKmh = newSpeed,
                    directFuelRateLPerHour = directFuelRate,
                    mafGramsPerSec = newMaf,
                    mapKpa = newMap,
                    intakeAirTempC = newIat,
                    engineLoadPercent = newLoad,
                    displacementLiters = settings.engineDisplacementLiters,
                    fuelType = settings.fuelType,
                    volumetricEfficiencyPercent = settings.volumetricEfficiencyPercent,
                )

                val newTripDistance = prev.tripDistanceKm + distanceDeltaKm
                fuelDeltaThisCycle = if (fuelEstimate != null) {
                    (fuelEstimate.litersPerHour.toDouble() / 3600.0) * dtSec
                } else {
                    0.0
                }
                val newTripFuelLiters = prev.tripFuelLiters + fuelDeltaThisCycle
                val avgL100 = if (newTripDistance >= 0.15 && newTripFuelLiters > 0.001) {
                    ((newTripFuelLiters / newTripDistance) * 100.0).toFloat().coerceIn(0.5f, 45.0f)
                } else {
                    prev.averageConsumptionL100
                }

                // Prefer real ECU fuel level (012F); otherwise use active vehicle's persisted virtual tank.
                val hasRealFuel = ecuFuel != null || (prev.fuelLevelPercent != null && !prev.fuelLevelIsEstimated)
                val resolvedFuelPercent: Float?
                val resolvedFuelEstimated: Boolean
                if (hasRealFuel) {
                    resolvedFuelPercent = ecuFuel ?: prev.fuelLevelPercent
                    resolvedFuelEstimated = false
                } else {
                    val virtLiters = settings.virtualFuelRemainingLiters
                    if (virtLiters != null && settings.tankCapacityLiters > 1f) {
                        resolvedFuelPercent = ((virtLiters / settings.tankCapacityLiters) * 100f).coerceIn(0f, 100f)
                        resolvedFuelEstimated = true
                    } else {
                        resolvedFuelPercent = null
                        resolvedFuelEstimated = false
                    }
                }

                prev.copy(
                    rpm = newRpm,
                    speedKmh = newSpeed,
                    coolantTempC = coolant ?: prev.coolantTempC,
                    engineLoadPercent = newLoad,
                    throttlePercent = throttle ?: prev.throttlePercent,
                    throttleLabel = activeThrottleCandidate?.label ?: prev.throttleLabel,
                    activeThrottlePid = activeThrottleCandidate?.cmd,
                    throttleSupported = activeThrottleCandidate != null,
                    intakeAirTempC = newIat,
                    intakeManifoldKpa = newMap,
                    fuelLevelPercent = resolvedFuelPercent,
                    fuelLevelIsEstimated = resolvedFuelEstimated,
                    batteryVoltage = voltage ?: prev.batteryVoltage,
                    mafGramsPerSec = newMaf,
                    oilTempC = oilTemp ?: prev.oilTempC,
                    estimatedGear = ObdParser.estimateGear(newRpm, newSpeed),
                    instantConsumptionL100 = fuelEstimate?.litersPer100Km,
                    instantFuelRateLPerHour = fuelEstimate?.litersPerHour,
                    averageConsumptionL100 = avgL100,
                    tripFuelLiters = newTripFuelLiters,
                    consumptionSource = fuelEstimate?.source ?: prev.consumptionSource,
                    milOn = monitorStatus?.first ?: prev.milOn,
                    dtcCount = monitorStatus?.second ?: prev.dtcCount,
                    pollingHz = smoothedHz,
                    tripDistanceKm = newTripDistance,
                    maxSpeedKmh = maxOf(prev.maxSpeedKmh, newSpeed),
                    maxRpm = maxOf(prev.maxRpm, newRpm),
                    tripElapsedSeconds = (System.currentTimeMillis() - sessionStartMs) / 1000L,
                    lastUpdatedMs = System.currentTimeMillis(),
                )
            }

            if (fuelDeltaThisCycle > 0.0) {
                pendingFuelPersistLiters += fuelDeltaThisCycle
                if (pendingFuelPersistLiters >= 0.02) {
                    onFuelConsumed(pendingFuelPersistLiters)
                    pendingFuelPersistLiters = 0.0
                }
            }

            cycle++
            delay(20L)
        }
    }

    private suspend fun <T> queryPid(pid: String, parser: (String) -> T?): T? {
        if (pid in disabledPids) return null
        val raw = ioMutex.withLock { sendCommandLocked(pid, timeoutMs = 1200L) }
        val parsed = parser(raw)
        if (parsed == null) {
            if (pid != "010C" && pid != "010D") {
                val misses = (unsupportedPidMisses[pid] ?: 0) + 1
                unsupportedPidMisses[pid] = misses
                if (misses >= 4) {
                    disabledPids.add(pid)
                }
            }
        } else {
            unsupportedPidMisses[pid] = 0
        }
        return parsed
    }

    private suspend fun <T> queryRaw(cmd: String, parser: (String) -> T?): T? {
        val raw = ioMutex.withLock { sendCommandLocked(cmd, timeoutMs = 1200L) }
        return parser(raw)
    }

    private suspend fun sendCommandLocked(command: String, timeoutMs: Long): String {
        val out = outputStream ?: throw IOException("Flux de sortie fermé")
        val input = inputStream ?: throw IOException("Flux d'entrée fermé")

        while (input.available() > 0) {
            input.read()
        }

        out.write("$command\r".toByteArray(Charsets.US_ASCII))
        out.flush()

        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val available = input.available()
            if (available > 0) {
                val byteRead = input.read()
                if (byteRead == -1) throw IOException("Connexion ELM327 fermée")
                val c = byteRead.toChar()
                if (c == '>') {
                    break
                }
                sb.append(c)
            } else {
                delay(8L)
            }
        }
        return sb.toString()
    }

    private fun closeSocketQuietly() {
        try {
            inputStream?.close()
        } catch (_: IOException) {
        }
        try {
            outputStream?.close()
        } catch (_: IOException) {
        }
        try {
            socket?.close()
        } catch (_: IOException) {
        }
        inputStream = null
        outputStream = null
        socket = null
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        private val OBD_NAME_HINTS = listOf(
            "OBD", "ELM", "VLINK", "V-LINK", "VGATE", "KONNWEI", "CARISTA", "TONWON",
            "BAFX", "SCANNER", "VEEPEAK", "CHX", "IOS-VLINK", "AUTOPHIX", "NEXPEAK",
        )

        fun isLikelyObdName(name: String): Boolean {
            val upper = name.uppercase()
            return OBD_NAME_HINTS.any { upper.contains(it) }
        }
    }
}
