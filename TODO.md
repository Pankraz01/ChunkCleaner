# TODO

- Region-Dateien kompakt schreiben nach Chunk-Löschung:
  - Option `compactRegionFiles` (default false) ergänzen.
  - Für geänderte Regionen alle verbleibenden Chunks in eine neue temp-`.mca` schreiben, fsyncen, dann atomar ersetzen.
  - Nur im Server-Thread laufen lassen, keine parallelen Saves/Loads währenddessen (z. B. Level-Save sperren).
  - Bei Fehlern temp-Datei löschen und Original unangetastet lassen; reichlich Logging.
  - Spieler verbieten sich währenddessen in der Region aufzuhalten. Sind Spieler in der Region teleportiere sie zum World Spawn mit entsprechender nachricht
  - Asynchron Laufen lassen, damit nicht alles in einem einzigen Thread läuft und der server nicht überlädt und crashed
  
