# Local `.ananas` save archive

The archive is a ZIP container with exactly two entries:

- `manifest.json`: `{"format":"ir.ananas.save","formatVersion":1}`
- `save.db`: the application's complete SQLite save database (active life, saved year choices, NPC memories, ledger, and schema metadata)

The SAF picker reads/writes the file; the application does not upload it. The archive is not encrypted: it contains the player's name and game history. Store it somewhere private.

Import accepts only the supported format version, rejects unexpected entries and archives over 32 MiB, checks SQLite `quick_check`, foreign key tables/character/world records, the save schema, and the exact current content-pack hash before replacing the active database. A mismatch or invalid archive leaves the active save untouched. Before installation, the app checkpoints WAL and keeps a private recovery copy, then copies validated rows into the live database in a single SQLite transaction; a failed copy rolls back rather than swapping database files. Import requires a separate confirmation because it replaces the current save and lineage.

The format is intentionally tied to the reviewed database schema/content version. A future incompatible schema or content pack must add an explicit migration or present a clear incompatibility result; never silently replay choices under changed content. Android SAF/provider round-trip, interruption, and device-level recovery tests remain required before release.
