# 0002: Bundled SQLite

Status: accepted

## Context

Data exists only on the device, so losing the database file loses everything. Room 3 opens it through a `SQLiteDriver`. With `AndroidSQLiteDriver`, Android's default error handler deletes a file it finds damaged: with the header overwritten the app restarts on an empty database without an error, and with a damaged page the file is gone after the read.

## Decision

`BundledSQLiteDriver`, which compiles SQLite into the app. A damaged file makes reads and writes fail with an error and stays on disk as it was.

## Options considered

| Option | Strength | Limit |
|---|---|---|
| `AndroidSQLiteDriver` | Nothing added to the APK | Deletes a damaged file |
| Own driver over Android's SQLite, with an error handler that keeps the file | Nothing added to the APK | Connection, statement and error handling to write and test ourselves |
| `BundledSQLiteDriver` | Official driver, keeps the file | Larger APK |

## Consequences

- The debug APK grows by 4.9 MB (11.2 to 16.1 MB) once the app includes `core/data`: one native library of 1.1 to 1.3 MB for each of four ABIs, of which a phone uses one.
- Every phone runs the same SQLite version, the one of `androidx.sqlite`, whatever its Android version. SQLite fixes come with updates of that library, not of the phone.
- Unit tests need the native library of the host, from `sqlite-bundled-jvm`.
- A damaged database now stops the reads instead of starting empty: recovering it needs the file or a backup.
