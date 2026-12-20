# Sonos Radio

Native Android-App zur Steuerung von Sonos-S1-Systemen und zum Abspielen von Internetradio über das lokale WLAN.

## Funktionen

- Automatische Erkennung von Sonos-S1-Geräten per SSDP
- Wiedergabe, Pause, Stopp, Lautstärke und Stummschaltung
- Speichern und Starten von Internetradiosendern
- Lokale Steuerung über die Sonos-UPnP/SOAP-Schnittstelle

## Voraussetzungen

- Android 6.0 oder neuer
- Sonos-S1-Gerät im selben WLAN wie das Android-Gerät
- Android Studio mit JDK 17 und Android SDK 35 zum Bauen

## Bauen

```bash
./gradlew assembleDebug
```

Das erzeugte APK liegt unter `app/build/outputs/apk/debug/`.

## Verwendung

1. App starten und das Sonos-System im selben WLAN verbinden.
2. „Netzwerk scannen“ ausführen und das gewünschte Sonos-Gerät auswählen.
3. Sendername und HTTP/HTTPS-Stream-URL eines Internetradios eintragen und speichern.
4. Den gespeicherten Sender auswählen und „Radio starten“ tippen.

Die App verwendet für Internetradio die Sonos-S1-URI `x-rincon-mp3radio://`. Nicht jeder Stream wird von jedem Sonos-Modell unterstützt.

## Netzwerkhinweis

Die lokale Sonos-Steuerung und einige Radio-Streams verwenden HTTP. Die App erlaubt daher Cleartext-Traffic, damit ältere Sonos-S1-Systeme und HTTP-Streams funktionieren. Das Android-Gerät und die Sonos-Geräte müssen im selben lokalen Netzwerk sein.
