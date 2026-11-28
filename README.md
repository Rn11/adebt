# Adebt

Minimalistische Android-App, um festzuhalten, wer dir wie viel schuldet.

- **Schnell erfassen:** Person + Betrag, optional Grund und Fälligkeit (mit Erinnerung)
- **Teilzahlungen:** werden automatisch mit den ältesten offenen Posten verrechnet (FIFO); einzelne Posten lassen sich abhaken
- **Archiv, Rückblick** (kumulativ, 30 Tage bis gesamt) und **Zeitstrahl**
- **NFC:** Tag in der App beschreiben (Person + Betrag + Grund). Scan bucht sofort – auch bei geschlossener App – mit „Rückgängig“
- **Sprache:** folgt der Handysprache (Deutsch, sonst Englisch)
- **Privat:** keine Internet-Berechtigung, keine Google-Bibliotheken, verschlüsselte Datenbank (SQLCipher), kein Cloud-Backup; passwortverschlüsselte Sicherungsdatei

## Installation

Unter [Releases](../../releases/latest) die Datei `Adebt.apk` auf dem Handy herunterladen und öffnen. Beim ersten Mal fragt Android, ob Installationen aus dieser Quelle erlaubt sind – einmal erlauben.

Updates: neue APK einfach drüber installieren (Daten bleiben erhalten). Mit [Obtainium](https://github.com/ImranR98/Obtainium) lassen sich Updates automatisch aus diesem Repository beziehen.

## Technik

Kotlin, Jetpack Compose, Room + SQLCipher, minSdk 26. Gebaut wird per GitHub Actions (`.github/workflows/build.yml`).

Hinweis Signatur: Der Schlüssel in `keystore/` ist bewusst im Repository, damit jeder Build dieselbe Signatur hat und Updates drüber installiert werden können. Vor einer Veröffentlichung auf F-Droid sollte er durch einen privaten Schlüssel (GitHub-Secret) ersetzt werden.
