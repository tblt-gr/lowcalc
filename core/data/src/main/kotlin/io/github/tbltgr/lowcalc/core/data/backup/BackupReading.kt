package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant

/** A file that was read, with the rows it gives. */
internal class ValidBackup(
    val file: BackupFile,
    val rows: BackupRows,
) : Backup {
    override val summary = BackupSummary(Instant.parse(file.createdAt), file.foods.size, file.meals.size)
}

internal fun readBackup(input: InputStream): BackupCheck {
    val bytes =
        try {
            input.readAtMost(MAX_BACKUP_BYTES)
        } catch (_: IOException) {
            null
        }
    return if (bytes == null) BackupCheck.Invalid else readBackup(bytes)
}

internal fun readBackup(bytes: ByteArray): BackupCheck =
    try {
        // One byte order mark is skipped, as editors add one.
        val text = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        if (isTooRecent(text)) BackupCheck.TooRecent else BackupCheck.Valid(parse(text))
    } catch (_: CharacterCodingException) {
        BackupCheck.Invalid
    } catch (_: IllegalArgumentException) {
        BackupCheck.Invalid
    }

/**
 * Reads the whole text for its version before anything else is judged, the format included: a later version may
 * change all the rest. Throws when the text is not a JSON object with a version.
 */
private fun isTooRecent(text: String): Boolean {
    var version: String? = null
    val scanner = JsonScanner(text)
    scanner.members { key -> if (key == "version") version = scanner.number() else scanner.skip() }
    scanner.end()
    val written = requireNotNull(version) { "No version" }
    // A whole number above 0.
    require(written.first() != '0' && written.all { it in '0'..'9' }) { "Not a version: $written" }
    return written != VERSION.toString()
}

private fun parse(text: String): ValidBackup {
    val scanner = JsonScanner(text)
    scanner.match(BackupFile.serializer().descriptor)
    scanner.end()
    val file = Json.decodeFromString<BackupFile>(text)
    return ValidBackup(file, file.toRows())
}

/** Null when the stream holds more than [limit] bytes, of which at most one chunk more is read. */
private fun InputStream.readAtMost(limit: Int): ByteArray? {
    val bytes = ByteArrayOutputStream()
    val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
    while (bytes.size() <= limit) {
        val count = read(chunk)
        if (count < 0) return bytes.toByteArray()
        bytes.write(chunk, 0, count)
    }
    return null
}
