# VidApp

Android-App zum Speichern von Videos, die **nicht in der Galerie** auftauchen.

## Funktionen
- **Unsichtbarer Tresor:** Videos landen in `Interner Speicher/VidApp` – jeder Ordner hat eine `.nomedia`-Datei, die Galerie zeigt sie also nicht an.
- **Hinzufügen** über den „+ Hinzufügen“-Knopf oder direkt aus der Galerie per **Teilen → VidApp**. Danach fragt die App, ob die Originale aus der Galerie gelöscht werden sollen.
- **Ordner:** anlegen, umbenennen, löschen (Videos wandern dann nach „Unsortiert“), Videos verschieben.
- **Favoriten:** Video gedrückt halten → Herz, oder im Player oben rechts. Favoriten liegen in `VidApp/.vidapp/favoriten.txt` und bleiben auch nach einer Neuinstallation erhalten.
- **Versteckt:** durchsucht das ganze Handy nach `.nomedia`- und versteckten Ordnern und zeigt alle Videos darin – auch Dateien ohne Endung. Von dort lassen sie sich abspielen, favorisieren oder in VidApp kopieren.
- **USB-Sicherung:** USB-Stick (OTG) als Ziel wählen → „Alle Videos sichern“ oder „Nur Favoriten“. Ordner werden auf dem Stick nachgebaut, schon vorhandene Videos übersprungen – es kommen also immer nur die neuen dazu.
- **Player** mit Vor/Zurück durch die aktuelle Liste, Vollbild, Querformat.

## Installieren
Jeder Push baut automatisch eine APK (GitHub Actions). Die neueste Version liegt unter **Releases** (`VidApp.apk`) – am Handy öffnen und installieren. Updates lassen sich ohne Deinstallieren drüberinstallieren.

Beim ersten Start „Zugriff auf alle Dateien“ erlauben.
