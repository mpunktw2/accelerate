package at.wima.accelerate

import at.wima.accelerate.sensor.ConnectRetry

/** Kind of the connection status; decides the colour of the dot. [key] for the log. */
enum class StatusKind(val key: String) {
    ERROR("error"),
    DISCONNECTED("disconnected"),
    CONNECTING("connecting"),
    CONNECTED("connected"),
}

/**
 * Connection status in the right bar (Story 58, R4): kind (dot), short [title] (one line) and optional [detail].
 * The texts are German (moving them to strings.xml is Story 60). One factory per row of the table in
 * claude/story58_4_plan.md, V2 (number in the comment). Addendum 1: "Bluetooth ist aus" is always an error.
 */
data class ConnectionStatus(val kind: StatusKind, val title: String, val detail: String? = null) {

    /** Title and detail in one line, e.g. for "Messung nicht gestartet: …". */
    val fullText: String get() = if (detail == null) title else "$title – $detail"

    /** Text of the "status:" log line. */
    val logText: String get() = "[${kind.key}] $fullText"

    /** The setup failed in the retry as well (Story 48): the detail gets "(nach 2 Versuchen)". */
    fun afterRetry(): ConnectionStatus =
        copy(detail = if (detail == null) AFTER_RETRY_DETAIL else detail + ConnectRetry.AFTER_RETRY_SUFFIX_DE)

    companion object {
        const val AFTER_RETRY_DETAIL = "nach 2 Versuchen"
        private const val TAP_CONNECT = "„Verbinden“ tippen"

        // --- disconnected, connecting, connected
        /** 1 */ fun disconnected() = ConnectionStatus(StatusKind.DISCONNECTED, "Getrennt")
        /** 2 */ fun scanning() = ConnectionStatus(StatusKind.CONNECTING, "Verbinde …", "suche Sensor")
        /** 3 */ fun connecting() = ConnectionStatus(StatusKind.CONNECTING, "Verbinde …", "baue Verbindung auf")
        /** 4 */ fun retrying() = ConnectionStatus(StatusKind.CONNECTING, "Verbinde …", "zweiter Versuch")
        /** 5 */ fun connected() = ConnectionStatus(StatusKind.CONNECTED, "Verbunden")
        /** 6 */ fun manualDisconnect() = ConnectionStatus(StatusKind.DISCONNECTED, "Getrennt", "von Hand – $TAP_CONNECT")
        /** 34 (Story 47) */ fun configuring() =
            ConnectionStatus(StatusKind.CONNECTING, "Verbinde …", "stelle Abtastrate ein")
        /** 7 */ fun background() = ConnectionStatus(StatusKind.DISCONNECTED, "Getrennt", "App im Hintergrund")

        // --- connection lost
        /** 8 */ fun lostUnreachable() = ConnectionStatus(
            StatusKind.ERROR, LOST,
            "Sensor nicht mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0",
        )
        /** 9, [statusDe] from Wt901BleClient.statusDe */
        fun lostStatus(statusDe: String) = ConnectionStatus(StatusKind.ERROR, LOST, statusDe)
        /** 10 */ fun lostBluetoothOff() = ConnectionStatus(StatusKind.ERROR, LOST, "Bluetooth ausgeschaltet")
        /** 11 */ fun bluetoothSwitchedOff() =
            ConnectionStatus(StatusKind.ERROR, "Bluetooth ausgeschaltet", "während des Verbindens")

        // --- setup failed (Wt901BleClient)
        /** 12, also from the activity */ fun noBluetooth() =
            ConnectionStatus(StatusKind.ERROR, "Kein Bluetooth", "auf diesem Gerät")
        /** 13 */ fun bluetoothNotReady() = ConnectionStatus(StatusKind.ERROR, "Bluetooth nicht bereit")
        /** 14 */ fun scanPermissionMissing() =
            ConnectionStatus(StatusKind.ERROR, PERMISSION_MISSING, "für die Bluetooth-Suche")
        /** 15 */ fun scanFailed(code: Int) =
            ConnectionStatus(StatusKind.ERROR, "Suche fehlgeschlagen", "Bluetooth-Suche, Code $code")
        /** 16 */ fun sensorNotFound() = ConnectionStatus(
            StatusKind.ERROR, "Sensor nicht gefunden", "aus, außer Reichweite oder mit anderem Gerät verbunden",
        )
        /** 17 */ fun connectPermissionMissing() =
            ConnectionStatus(StatusKind.ERROR, PERMISSION_MISSING, "für die Bluetooth-Verbindung")
        /** 18 */ fun connectImpossible() =
            ConnectionStatus(StatusKind.ERROR, NOT_CONNECTED, "Verbindungsaufbau nicht möglich")
        /** 19 */ fun setupTimeout(seconds: Long) =
            ConnectionStatus(StatusKind.ERROR, NOT_CONNECTED, "Zeitüberschreitung beim Aufbau nach $seconds s")
        /** 20, [statusDe] from Wt901BleClient.statusDe */
        fun setupFailed(statusDe: String) = ConnectionStatus(StatusKind.ERROR, NOT_CONNECTED, statusDe)
        /** 21, [status] null when discoverServices() could not be started */
        fun servicesUnavailable(status: Int?) = ConnectionStatus(
            StatusKind.ERROR, NO_DATA,
            "Dienste des Sensors nicht abrufbar" + (status?.let { " (Status $it)" } ?: ""),
        )
        /** 22 */ fun serviceMissing() = ConnectionStatus(StatusKind.ERROR, NO_DATA, "Sensor-Dienst FFE5 fehlt")
        /** 23 */ fun characteristicMissing() =
            ConnectionStatus(StatusKind.ERROR, NO_DATA, "Sensor-Kennwert FFE4 fehlt")
        /** 24, [status] null when the request could not be started */
        fun notificationsFailed(status: Int?) = ConnectionStatus(
            StatusKind.ERROR, NO_DATA,
            "Benachrichtigungen nicht einschaltbar" + (status?.let { " (Status $it)" } ?: ""),
        )

        // --- checks before connecting (MainActivity)
        /** 25 */ fun bluetoothEnableDenied() =
            ConnectionStatus(StatusKind.ERROR, BLUETOOTH_OFF, "Einschalten abgelehnt")
        /** 26 */ fun bluetoothEnabled() = ConnectionStatus(
            StatusKind.DISCONNECTED, "Getrennt", "Bluetooth eingeschaltet – bitte $TAP_CONNECT",
        )
        /** 27 */ fun bluetoothOffAuto() = ConnectionStatus(StatusKind.ERROR, BLUETOOTH_OFF, TAP_CONNECT)
        /** 28 */ fun bluetoothOffInfo() = ConnectionStatus(StatusKind.ERROR, BLUETOOTH_OFF)
        /** 29 */ fun bluetoothOffError() = ConnectionStatus(StatusKind.ERROR, BLUETOOTH_OFF)
        /** 30 */ fun bluetoothOffUseSettings() =
            ConnectionStatus(StatusKind.ERROR, BLUETOOTH_OFF, "bitte in den Einstellungen einschalten")
        /** 31 */ fun locationOff() = ConnectionStatus(
            StatusKind.ERROR, "Standort ist aus", "unter Android 11 für die Bluetooth-Suche nötig",
        )
        /** 32/33, [name] = "„Geräte in der Nähe“" or "„Standort“"; [blocked] = the system shows no dialog any more */
        fun permissionMissing(name: String, blocked: Boolean) = ConnectionStatus(
            StatusKind.ERROR, PERMISSION_MISSING,
            if (blocked) "$name – bitte in den App-Einstellungen erlauben" else "$name – bei $TAP_CONNECT_QUOTED bitte zulassen",
        )

        private const val LOST = "Verbindung verloren"
        private const val PERMISSION_MISSING = "Berechtigung fehlt"
        private const val NOT_CONNECTED = "Sensor nicht verbunden"
        private const val NO_DATA = "Keine Daten vom Sensor"
        private const val BLUETOOTH_OFF = "Bluetooth ist aus"
        private const val TAP_CONNECT_QUOTED = "„Verbinden“"
    }
}
