# hero-ai-server

Local Kotlin (`Ktor` + `Room 3` `@Fts5` + `BundledSQLiteDriver`) sidecar server for the **HVTK Lab Hero AI Suite**.

- Listens on `http://127.0.0.1:18420` (override via `--port`).
- Stores hero memories and campaign timelines in `%LOCALAPPDATA%\HVTKLab\hero-ai-server\data\memory.db` (override via `--db`).
- Tuned for `-Xmx128m`.

> Fan-made project. Not affiliated with, endorsed by, or sponsored by FreeWing. No game assets are distributed here.
