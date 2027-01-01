package io.github.tbltgr.lowcalc.feature.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

private const val AUTHORITY = "test.documents"

/** One document, backed by a file, that does what a documents provider does with it. */
internal class OneDocumentProvider : ContentProvider() {
    lateinit var file: File
    var givesSize = true
    var deleted: Uri? = null

    override fun onCreate() = true

    override fun openFile(
        uri: Uri,
        mode: String,
    ): ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor =
        MatrixCursor(arrayOf(OpenableColumns.SIZE)).apply {
            addRow(arrayOf(if (givesSize) file.length() else null))
        }

    @Suppress("DEPRECATION") // The typed getter is newer than the app's minimum.
    override fun call(
        method: String,
        arg: String?,
        extras: Bundle?,
    ): Bundle {
        deleted = extras?.getParcelable("uri")
        return Bundle()
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0
}

@RunWith(RobolectricTestRunner::class)
class ContentBackupFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val document = Uri.parse("content://$AUTHORITY/document/backup")
    private val files =
        ContentBackupFiles(ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver)
    private lateinit var provider: OneDocumentProvider

    @Before
    fun setUp() {
        provider = Robolectric.buildContentProvider(OneDocumentProvider::class.java).create(AUTHORITY).get()
        provider.file = folder.newFile()
    }

    @Test
    fun writingOverALongerFileLeavesNothingOfIt() {
        provider.file.writeText("a much longer backup than the new one")

        checkNotNull(files.openToWrite(document)).use { it.write("short".toByteArray()) }

        assertEquals("short", provider.file.readText())
    }

    @Test
    fun theDocumentIsRead() {
        provider.file.writeText("short")

        assertEquals("short", checkNotNull(files.openToRead(document)).use { it.readBytes().decodeToString() })
    }

    @Test
    fun onlyADocumentOfNoByteIsEmpty() {
        assertTrue(files.isEmpty(document))

        provider.file.writeText("x")
        assertFalse(files.isEmpty(document))

        provider.file.writeText("")
        provider.givesSize = false
        assertFalse(files.isEmpty(document))
    }

    @Test
    fun aDocumentIsDeletedByItsProvider() {
        assertTrue(files.delete(document))

        assertEquals(document, provider.deleted)
    }
}
