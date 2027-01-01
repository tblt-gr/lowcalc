package io.github.tbltgr.lowcalc.feature.settings

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import java.io.InputStream
import java.io.OutputStream

/**
 * The documents that the user picks for a backup, which any app can provide: every function can block
 * for a long time and throw.
 */
interface BackupFiles {
    fun openToRead(document: Uri): InputStream?

    fun openToWrite(document: Uri): OutputStream?

    /** False when the provider does not say. */
    fun isEmpty(document: Uri): Boolean

    fun delete(document: Uri): Boolean
}

class ContentBackupFiles(
    private val resolver: ContentResolver,
) : BackupFiles {
    override fun openToRead(document: Uri): InputStream? = resolver.openInputStream(document)

    // Truncated first: a file written over a longer one would keep its end, and could not be read.
    override fun openToWrite(document: Uri): OutputStream? = resolver.openOutputStream(document, "wt")

    override fun isEmpty(document: Uri): Boolean =
        resolver.query(document, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
            it.moveToFirst() && !it.isNull(0) && it.getLong(0) == 0L
        } == true

    override fun delete(document: Uri): Boolean = DocumentsContract.deleteDocument(resolver, document)
}
