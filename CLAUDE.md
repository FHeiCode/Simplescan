# Simplescan – Arbeitsregeln für Claude

Android-App (Kotlin, Jetpack Compose, Material3, JDK 17). Antworten und Kommentare auf Deutsch, in einfacher Sprache.

## Branches
- Funktionen: `feature/<kurzname>` (kommen aus dem Chat).
- Fehlerbehebungen: `fix/<Issue-Nr>-<kurzname>` (kommen als GitHub-Issue).
- Immer vom aktuellen `main` abzweigen. Nie direkt auf `main` pushen.

## Fehlerbehebung aus einem Issue
1. Issue samt Kommentaren lesen. Unklar → im Issue nachfragen, nichts ändern.
2. Ursache im Code suchen, bevor geändert wird. Die Ursache im Commit, im PR-Text und als Code-Kommentar mit „Issue #N“ nennen.
3. Branch `fix/<N>-<kurzname>` anlegen, ändern, README nachziehen. `version.txt` und `release-notes.md` **nicht** ändern.
4. Lokal testen: `gradle assembleDebug` muss durchlaufen; reine Logik mit kleinen Tests prüfen.
5. Commit mit `Fixes #N`, pushen, Pull Request gegen `main` mit `Fixes #N` im Text.
6. Der Push startet den Testbuild „Android-Build“ auf dem Branch. Im PR kommentieren: Ursache in einem Satz, was auf dem Handy zu prüfen ist, Link zu den Build-Läufen des Branches (`https://github.com/<repo>/actions?query=branch%3A<branch>`), und die Release-Frage:
   > Release erstellen? Antworte mit `@claude release`, `@claude release major` oder `@claude kein release`.
7. Nicht selbst mergen. Gemergt wird vom Repo-Besitzer.

## Antwort auf die Release-Frage (Kommentar im PR)
- `@claude kein release`: nichts an der Version ändern, kurz bestätigen, dass der PR gemergt werden kann.
- `@claude release` oder `@claude release major`: auf dem PR-Branch
  1. neue Version nach der Versionsregel berechnen, in `version.txt` schreiben,
  2. `release-notes.md` neu schreiben: erste Zeile Titel, Leerzeile, dann kurze Stichpunkte zu allen Änderungen seit dem letzten Release (`gh release view --json tagName` und `git log v<letzte>..HEAD`), einfache Sprache,
  3. committen, pushen, im PR „Version X, bereit zum Mergen“ kommentieren.
  Nach dem Merge legt „Android-Build“ auf `main` das Release `v<Version>` mit APK selbst an.
- **PR schon gemergt** (z. B. vor der Antwort gemergt): Nicht beim Link stehen bleiben. Stattdessen
  1. neuen Branch `fix/release-<Version>` vom aktuellen `main` anlegen, darauf nur `version.txt` und `release-notes.md` wie oben ändern, committen, pushen,
  2. selbst einen Pull Request gegen `main` anlegen: `gh pr create --base main --head fix/release-<Version> --title "Version <Version>" --body "Release zu #<Issue> (PR #<alter PR> war schon gemergt)."`,
  3. im alten PR kommentieren: Link zum neuen PR und „bitte mergen, danach entsteht das Release“.
  Nicht selbst mergen.

## Versionsregel (MAJOR.MINOR.PATCH)
Ausgangspunkt ist das letzte Release (`gh release view --json tagName`), sonst `version.txt`.
- `fix/…` → letzte Stelle +1 (2.22.3 → 2.22.4)
- `feature/…` → mittlere Stelle +1, letzte auf 0 (2.22.3 → 2.23.0)
- Major (`@claude release major`) → erste Stelle +1, andere auf 0 (2.22.3 → 3.0.0)
- Wurde seit dem letzten Release schon ohne Release gemergt, gilt die höchste Stufe aller Änderungen; nur einmal hochzählen.

## Code
- Schichten: `data/` (Dateinamen `FileNames`, Speichern `PdfStorage`, Einstellungen und Verlauf `SettingsStore` mit DataStore), `ui/` (ViewModel, Screens, Theme).
- Eigener Scanner (`ui/OwnScannerScreen`, `PagesOverview`, `PagePreview`, `CornerEditor`, `ScanSession`): CameraX für Kamera, OpenCV für Seitenerkennung (`PageDetector`), Entzerren und Filter (`ImageFilters`). Reine Logik in `QuadMath` (Ecken, echtes Seitenverhältnis), `QuadStabilizer`, `AutoCaptureTracker`, `EditGeometry`, `BwCurve`, `PdfPages`; PDF selbst geschrieben (`JpegPdfWriter`). Kein Google-Scanner mehr. Berechtigung CAMERA. Änderungen an der Seitenerkennung vorher mit `tools/erkennung-test` (Python-Nachbau mit künstlichen Testfotos) nachmessen.
- Visitenkarten (`ui/CardScreen`, Scanner mit `cardMode`): Texterkennung `CardOcr` (ML Kit text-recognition, gebündelt), unsichere Zeichen/Wörter entfernt `OcrCleanup` (reine Logik, Tests), Zuordnung `CardParser` (reine Logik, Tests), Kontakt per `ContactsContract.Intents.Insert` (keine Berechtigung), vCard über FileProvider (`${applicationId}.files`, `cache/vcard`).
- Speichern: Download-Ordner über MediaStore, eigener Ordner über den Ordnerauswahl-Dialog (dauerhafte URI-Freigabe), Nextcloud/WebDAV per OkHttp (`WebDavClient`, Adressen in `WebDavPaths`, Passwort verschlüsselt über `SecretBox`). Keine Speicherberechtigungen; INTERNET nur für WebDAV.
- Reine Logik in `FileNames`/`ScanListCodec`/`WebDavPaths` mit Tests in `app/src/test`.
- `CancellationException` immer weiterwerfen; Fehler als verständliche Meldung statt Absturz.
- Keine fremden Marken oder Logos nachbauen.
