package at.wima.accelerate

import org.junit.Assert.assertEquals
import org.junit.Test

/** Every row of the status table in claude/story58_4_plan.md (V2, titles from F2, addendum 1: Bluetooth off = error). */
class ConnectionStatusTest {

    private fun check(s: ConnectionStatus, kind: StatusKind, title: String, detail: String?) {
        assertEquals(kind, s.kind)
        assertEquals(title, s.title)
        assertEquals(detail, s.detail)
    }

    @Test
    fun disconnectedConnectingConnected() {
        check(ConnectionStatus.disconnected(), StatusKind.DISCONNECTED, "Getrennt", null)
        check(ConnectionStatus.scanning(), StatusKind.CONNECTING, "Verbinde …", "suche Sensor")
        check(ConnectionStatus.connecting(), StatusKind.CONNECTING, "Verbinde …", "baue Verbindung auf")
        check(ConnectionStatus.retrying(), StatusKind.CONNECTING, "Verbinde …", "zweiter Versuch")
        check(ConnectionStatus.connected(), StatusKind.CONNECTED, "Verbunden", null)
        check(ConnectionStatus.configuring(), StatusKind.CONNECTING, "Verbinde …", "stelle Abtastrate ein")
        check(ConnectionStatus.manualDisconnect(), StatusKind.DISCONNECTED, "Getrennt", "von Hand – „Verbinden“ tippen")
        check(ConnectionStatus.background(), StatusKind.DISCONNECTED, "Getrennt", "App im Hintergrund")
    }

    @Test
    fun connectionLost() {
        check(
            ConnectionStatus.lostUnreachable(), StatusKind.ERROR, "Verbindung verloren",
            "Sensor nicht mehr erreichbar – außer Reichweite oder abgeschirmt, Status 0",
        )
        check(
            ConnectionStatus.lostStatus("Status 8: Zeitüberschreitung der Verbindung"), StatusKind.ERROR,
            "Verbindung verloren", "Status 8: Zeitüberschreitung der Verbindung",
        )
        check(ConnectionStatus.lostBluetoothOff(), StatusKind.ERROR, "Verbindung verloren", "Bluetooth ausgeschaltet")
        check(ConnectionStatus.bluetoothSwitchedOff(), StatusKind.ERROR, "Bluetooth ausgeschaltet", "während des Verbindens")
    }

    @Test
    fun setupFailures() {
        check(ConnectionStatus.noBluetooth(), StatusKind.ERROR, "Kein Bluetooth", "auf diesem Gerät")
        check(ConnectionStatus.bluetoothNotReady(), StatusKind.ERROR, "Bluetooth nicht bereit", null)
        check(ConnectionStatus.scanPermissionMissing(), StatusKind.ERROR, "Berechtigung fehlt", "für die Bluetooth-Suche")
        check(ConnectionStatus.scanFailed(2), StatusKind.ERROR, "Suche fehlgeschlagen", "Bluetooth-Suche, Code 2")
        check(
            ConnectionStatus.sensorNotFound(), StatusKind.ERROR, "Sensor nicht gefunden",
            "aus, außer Reichweite oder mit anderem Gerät verbunden",
        )
        check(
            ConnectionStatus.connectPermissionMissing(), StatusKind.ERROR, "Berechtigung fehlt",
            "für die Bluetooth-Verbindung",
        )
        check(
            ConnectionStatus.connectImpossible(), StatusKind.ERROR, "Sensor nicht verbunden",
            "Verbindungsaufbau nicht möglich",
        )
        check(
            ConnectionStatus.setupTimeout(15), StatusKind.ERROR, "Sensor nicht verbunden",
            "Zeitüberschreitung beim Aufbau nach 15 s",
        )
        check(
            ConnectionStatus.setupFailed("Status 133: allgemeiner Bluetooth-Fehler"), StatusKind.ERROR,
            "Sensor nicht verbunden", "Status 133: allgemeiner Bluetooth-Fehler",
        )
        check(
            ConnectionStatus.servicesUnavailable(null), StatusKind.ERROR, "Keine Daten vom Sensor",
            "Dienste des Sensors nicht abrufbar",
        )
        check(
            ConnectionStatus.servicesUnavailable(129), StatusKind.ERROR, "Keine Daten vom Sensor",
            "Dienste des Sensors nicht abrufbar (Status 129)",
        )
        check(ConnectionStatus.serviceMissing(), StatusKind.ERROR, "Keine Daten vom Sensor", "Sensor-Dienst FFE5 fehlt")
        check(
            ConnectionStatus.characteristicMissing(), StatusKind.ERROR, "Keine Daten vom Sensor",
            "Sensor-Kennwert FFE4 fehlt",
        )
        check(
            ConnectionStatus.notificationsFailed(null), StatusKind.ERROR, "Keine Daten vom Sensor",
            "Benachrichtigungen nicht einschaltbar",
        )
        check(
            ConnectionStatus.notificationsFailed(3), StatusKind.ERROR, "Keine Daten vom Sensor",
            "Benachrichtigungen nicht einschaltbar (Status 3)",
        )
    }

    @Test
    fun checksBeforeConnecting() {
        check(ConnectionStatus.bluetoothEnableDenied(), StatusKind.ERROR, "Bluetooth ist aus", "Einschalten abgelehnt")
        check(
            ConnectionStatus.bluetoothEnabled(), StatusKind.DISCONNECTED, "Getrennt",
            "Bluetooth eingeschaltet – bitte „Verbinden“ tippen",
        )
        check(ConnectionStatus.bluetoothOffAuto(), StatusKind.ERROR, "Bluetooth ist aus", "„Verbinden“ tippen")
        check(ConnectionStatus.bluetoothOffInfo(), StatusKind.ERROR, "Bluetooth ist aus", null)
        check(ConnectionStatus.bluetoothOffError(), StatusKind.ERROR, "Bluetooth ist aus", null)
        check(
            ConnectionStatus.bluetoothOffUseSettings(), StatusKind.ERROR, "Bluetooth ist aus",
            "bitte in den Einstellungen einschalten",
        )
        check(
            ConnectionStatus.locationOff(), StatusKind.ERROR, "Standort ist aus",
            "unter Android 11 für die Bluetooth-Suche nötig",
        )
        check(
            ConnectionStatus.permissionMissing("„Geräte in der Nähe“", blocked = false), StatusKind.ERROR,
            "Berechtigung fehlt", "„Geräte in der Nähe“ – bei „Verbinden“ bitte zulassen",
        )
        check(
            ConnectionStatus.permissionMissing("„Standort“", blocked = true), StatusKind.ERROR,
            "Berechtigung fehlt", "„Standort“ – bitte in den App-Einstellungen erlauben",
        )
    }

    @Test
    fun titlesAreShort() {
        val all = listOf(
            ConnectionStatus.disconnected(), ConnectionStatus.scanning(), ConnectionStatus.connected(),
            ConnectionStatus.lostUnreachable(), ConnectionStatus.bluetoothSwitchedOff(), ConnectionStatus.noBluetooth(),
            ConnectionStatus.bluetoothNotReady(), ConnectionStatus.scanFailed(1), ConnectionStatus.sensorNotFound(),
            ConnectionStatus.connectImpossible(), ConnectionStatus.serviceMissing(), ConnectionStatus.locationOff(),
            ConnectionStatus.permissionMissing("„Standort“", true), ConnectionStatus.bluetoothOffError(),
        )
        for (s in all) assert(s.title.length <= 25) { "title too long: ${s.title}" }
    }

    @Test
    fun afterRetryAppendsToDetailOrBecomesDetail() {
        assertEquals(
            "Status 133: allgemeiner Bluetooth-Fehler (nach 2 Versuchen)",
            ConnectionStatus.setupFailed("Status 133: allgemeiner Bluetooth-Fehler").afterRetry().detail,
        )
        assertEquals("nach 2 Versuchen", ConnectionStatus.bluetoothNotReady().afterRetry().detail)
        assertEquals(StatusKind.ERROR, ConnectionStatus.sensorNotFound().afterRetry().kind)
    }

    @Test
    fun fullTextAndLogText() {
        val s = ConnectionStatus.sensorNotFound()
        assertEquals("Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden", s.fullText)
        assertEquals("[error] Sensor nicht gefunden – aus, außer Reichweite oder mit anderem Gerät verbunden", s.logText)
        assertEquals("[disconnected] Getrennt", ConnectionStatus.disconnected().logText)
    }
}
