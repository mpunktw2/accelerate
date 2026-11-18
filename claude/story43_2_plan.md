# Story 43 – Auslieferung an Heli (Version 49) – Plan

Stand 18.11.2026. Antwort auf `claude/story43_1_briefing.md`, V1–V5 nur lesend geprüft. `how2deploy_android.md`
liegt nicht im Repo. Laut Manfred reicht das Briefing (Version 49, versionName „49“, Commit „49: Story A43 -
Auslieferung an Heli“, leichte Tags `v49` und nach dem S24-Test `v49-rel`).

## V1 Repo

- `HEAD` = `433ced3 48: Story A48 - Wiederholversuch bei Bluetooth-Fehler 133`, Tag `v48` zeigt genau darauf.
- `git status`: sauber bis auf die Story-Dateien `claude/story43_1_briefing.md` und `claude/story43_2_plan.md`
  (neu, nicht versioniert).
- `.gitignore` enthält `*.jks`, `*.keystore`, `keystore.properties` ✔.

## V2 Signierung

**`keystore.properties.template`** (Repo-Wurzel, ins Git):
```
# Copy to keystore.properties (ignored by Git) and fill in both passwords.
storeFile=S:/accelerate/0pgm/res/keystore/accelerate-release.jks
storePassword=
keyAlias=accelerate
keyPassword=
```

**Entwurf `app/build.gradle.kts`:**
```kotlin
import java.util.Properties

// Release signing: read from keystore.properties in the repo root (not versioned)
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val signingKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val missingKeys = signingKeys.filter { keystoreProps.getProperty(it).isNullOrBlank() }
val releaseSigningProblem: String? = when {
    !keystorePropsFile.exists() -> "file not found: $keystorePropsFile (copy keystore.properties.template)"
    missingKeys.isNotEmpty() -> "missing or empty entries in keystore.properties: ${missingKeys.joinToString()}"
    !file(keystoreProps.getProperty("storeFile")).exists() ->
        "keystore not found: ${keystoreProps.getProperty("storeFile")}"
    else -> null
}

android {
    // ... wie bisher; versionCode = 49, versionName = "49"
    signingConfigs {
        if (releaseSigningProblem == null) create("release") {
            storeFile = file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (releaseSigningProblem == null) signingConfig = signingConfigs.getByName("release")
        }
    }
}

// Without valid signing data the release APK must not be built (no silent unsigned APK)
val checkReleaseSigning = tasks.register("checkReleaseSigning") {
    val problem = releaseSigningProblem
    doLast { if (problem != null) throw GradleException("Release signing not configured: $problem") }
}
tasks.matching { it.name == "packageRelease" }.configureEach { dependsOn(checkReleaseSigning) }
```

**Verhalten:**
- Debug-Builds und `installDebug` laufen ohne die Datei.
- `assembleRelease` ohne Datei, mit leerem Eintrag oder ohne `.jks` bricht ab, mit der Meldung „Release signing not
  configured: …“ und dem genauen Grund.
- Die Prüfung hängt bewusst an `packageRelease` und nicht an `preReleaseBuild`. Grund: `gradlew test` führt auch
  `testReleaseUnitTest` aus und würde sonst ohne `keystore.properties` scheitern.
- Configuration Cache ist nicht eingeschaltet (`gradle.properties`). Die Task hält den Fehlertext trotzdem als
  einfachen String und greift nicht auf `project` zu.
- Kommentar über `versionCode`: Der Verweis auf `how2deploy_android.md` wird ersetzt durch „versionCode =
  N, fortlaufend je Story-Commit“.

**`keytool`-Befehl für Manfred** (PowerShell; Manfred führt ihn selbst aus und tippt das Passwort zweimal ein):
```powershell
New-Item -ItemType Directory -Force 'S:\accelerate\0pgm\res\keystore'
& 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe' -genkeypair -v `
  -keystore 'S:\accelerate\0pgm\res\keystore\accelerate-release.jks' -storetype PKCS12 `
  -alias accelerate -keyalg RSA -keysize 2048 -validity 10000 `
  -dname 'CN=WiMa Accelerate, O=WiMa, C=AT'
```
- Geprüft: `keytool.exe` ist im JBR vorhanden. Der Ordner `res\keystore` existiert noch nicht (`res` schon), und
  `keytool` legt keine Ordner an, deshalb steht die erste Zeile dabei.
- Bei PKCS12 gilt ein Passwort für Speicher und Schlüssel. `keytool` fragt nur einmal (mit Wiederholung). In
  `keystore.properties` steht es deshalb bei `storePassword` und `keyPassword` gleich.
- 10000 Tage sind etwa 27 Jahre. **Geht der Schlüssel verloren, kann man keine Updates mehr über die installierte
  App installieren.** Dann bleibt nur Deinstallieren, und die Kalibrierung ist weg. Deshalb die Sicherung in
  KeePass.

## V3 Anzeige Rel/Dev

- Die Versionszeile entsteht in `SensorScreen.kt:94` (`Text("Accelerate $versionName")`). Den Wert übergibt
  `MainActivity.kt:106` (`BuildConfig.VERSION_NAME`). Das Start-Log steht in `MainActivity.kt:69`.
- `buildConfig = true` ist schon eingeschaltet, `BuildConfig.BUILD_TYPE` gibt es also („debug“ / „release“).
- Neu ist eine kleine reine Funktion `versionLabel(versionName, buildType)` in `AppVersion.kt`:
  `"release"` → „49 (Rel)“, `"debug"` → „49 (Dev)“. Jeder andere Build-Typ wird offen angezeigt, z. B. „49 (xyz)“,
  ohne stillen Ersatzwert.
- `MainActivity` übergibt `versionLabel(BuildConfig.VERSION_NAME, BuildConfig.BUILD_TYPE)` an den Screen und ans
  Log: „App started, version 49 (Rel), SDK 36“. `SensorScreen` bleibt unverändert und zeigt „Accelerate 49 (Rel)“.
- Unit-Test `AppVersionTest` mit 3 Fällen: release, debug, anderer Typ.

## V4 Release-Build

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; .\gradlew.bat assembleRelease
```
- Ausgabe: `app\build\outputs\apk\release\app-release.apk`. Ohne Signierung hieße die Datei
  `app-release-unsigned.apk`, das verhindert `checkReleaseSigning`.
- `assembleRelease` führt auch `lintVitalRelease` aus. Findet Lint dabei schwere Fehler, kommen sie in den Bericht
  und werden nicht unterdrückt.
- Archiv: `S:\accelerate\0pgm\releases-android\` existiert noch nicht und wird angelegt. Danach
  `Copy-Item app\build\outputs\apk\release\app-release.apk S:\accelerate\0pgm\releases-android\accelerate-v49.apk`.
- Signatur prüfen (build-tools 36.0.0 sind vorhanden, `apksigner.bat` braucht dasselbe `JAVA_HOME`):
  `& "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0\apksigner.bat" verify --verbose --print-certs <apk>`
  Erwartet: „Verified using v2 scheme: true“, Zertifikat „CN=WiMa Accelerate, O=WiMa, C=AT“, SHA-256 des
  Zertifikats in den Bericht.
- Version prüfen: `aapt2 dump badging <apk>` mit `versionCode='49' versionName='49'`.
- Größe: Die Debug-APK hat 29,6 MB. Ohne Verkleinerung wird die Release-APK ähnlich groß, etwa 25–30 MB. Für
  WhatsApp als Dokument ist das kein Problem.

## V5 Android 17 / S24

- **Bluetooth-Berechtigungen:** Laut den Android-17-Verhaltensänderungen gibt es keine Änderung an
  `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`. Der Dialog „Geräte in der Nähe“ erscheint wie am S20. Die neue Berechtigung
  für das lokale Netzwerk (`ACCESS_LOCAL_NETWORK`, targetSdk 37) gilt für WLAN/LAN und nicht für BLE, sie betrifft
  uns also nicht. Die neue automatische Neukopplung betrifft nur gekoppelte Geräte, die App koppelt den Sensor
  nicht.
- **Querformat:** Ab targetSdk 37 wird die Sperre auf Querformat nur auf großen Bildschirmen (≥ 600 dp, Tablets)
  ignoriert. Auf Handys gilt sie weiter. Tab A ist ohnehin nicht Teil der Story.
- **Installation aus Datei:** Android fragt einmal, ob WhatsApp Apps installieren darf („Unbekannte Apps“). Play
  Protect kennt den neuen Schlüssel nicht. Dann kommt eine Warnung, z. B. „App scannen“ oder „Trotzdem
  installieren“. Auf Samsung-Handys kann der **„Auto Blocker“** (Einstellungen → Sicherheit und Datenschutz) die
  Installation aus Dateien ganz sperren. Dann muss man ihn für die Installation ausschalten. Das kommt in die
  Kurzanleitung, falls Heli ein Samsung hat.
- **Entwickler-Verifizierung von Google:** In Brasilien, Indonesien, Singapur und Thailand gilt seit 30.09.2026,
  dass Apps aus Dateien nur noch von registrierten Entwicklern installiert werden können. Für Europa ist das erst
  ab 2027 angekündigt, ein genaues Datum gibt es nicht. **Für Version 49 heißt das: nichts zu tun.** Für spätere
  Updates könnte eine (kostenlose) Registrierung von Paketname und Schlüssel nötig werden. Das ist eine eigene
  Story und nicht Teil von dieser.
- **Randlose Darstellung (Edge-to-Edge), ein Risiko, das am S20 nicht sichtbar ist:** Ab Android 15 zeichnen Apps
  mit targetSdk ≥ 35 zwingend bis unter Statusleiste und Navigationsleiste. Ab targetSdk 36 geht kein Abschalten
  mehr. Die App hat dafür keine Abstände (keine Insets). Das S20 hat Android 13 und zeigt das nicht. Auf dem S24
  und bei Heli können deshalb die Meldungszeile oben, „Accelerate 49 (Rel)“ und die Knöpfe rechts teilweise unter
  der Navigationsleiste oder der Kamera-Aussparung liegen. → **F1**

## Fragen an Manfred

- **F1 Edge-to-Edge:** Soll ich die Abstände zu den Systemleisten einbauen? Das wäre eine Zeile,
  `Modifier.windowInsetsPadding(WindowInsets.safeDrawing)` um den ganzen Screen. Das ist eine Abweichung vom
  Briefing (Out of Scope sind nur Messung/Kalibrierung/Verbindung). Am S20 ändert sich nichts, prüfen kann man es
  nur am S24. Ohne Änderung sieht man das Ergebnis erst beim Abnahmetest 4.
  **Empfehlung: ja.**
- **F2 Ordner:** Darf ich `S:\accelerate\0pgm\releases-android\` anlegen? Den Ordner `res\keystore` legt
  Manfred mit der ersten Zeile des `keytool`-Befehls selbst an.
- **F3 Zertifikatsname:** Ist `CN=WiMa Accelerate, O=WiMa, C=AT` in Ordnung? Der Name steht im Zertifikat und ist
  für jeden lesbar, der die APK prüft.

## Umsetzung nach Freigabe

1. `keystore.properties.template`, Signierung und Prüfung in `app/build.gradle.kts`, Version 49 / „49“,
   `AppVersion.kt` und Test, `MainActivity` (Screen und Log). Falls F1 = ja: Insets-Abstand in `SensorScreen`.
2. `gradlew test` (ohne `keystore.properties`), `assembleRelease` ohne Datei → Abbruch mit Meldung prüfen,
   `installDebug` aufs S20 → „Accelerate 49 (Dev)“.
3. Bericht `claude/story43_3_bericht.md` mit dem `keytool`-Befehl und den Schritten für `keystore.properties`,
   dann **warten**, bis Manfred den Schlüssel angelegt hat.
4. `assembleRelease`, `apksigner verify`, `aapt2 dump badging`, Größe; Kopie als `accelerate-v49.apk` ins Archiv.
5. Bericht ergänzen: Ergebnis, Abnahmetests, Kurzanleitung für Heli. Nicht committen.

## Quellen V5

- https://developer.android.com/about/versions/17/behavior-changes-17
- https://developer.android.com/about/versions/17/behavior-changes-all
- https://support.google.com/android-developer-console/answer/16561738
- https://www.androidauthority.com/android-sideloading-changes-timeline-3679204/
