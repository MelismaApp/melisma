package com.melisma.app.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a folder's own answer is taken to mean, since older copies are deleted on the strength of it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentFolderTest {

    /** A folder holding one file, that will not delete it. */
    class Documents : ContentProvider() {
        override fun onCreate() = true
        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = MatrixCursor(arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID)).apply {
            addRow(arrayOf("root/here.json"))
            extras = answer
        }

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle? = error("will not $method")
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    }

    private val tree = DocumentsContract.buildTreeDocumentUri(AUTHORITY, "root")
    private fun id(name: String) = DocumentsContract.buildDocumentUriUsingTree(tree, "root/$name").toString()

    private fun folder(extras: Bundle = Bundle.EMPTY): DocumentFolder {
        answer = extras
        Robolectric.setupContentProvider(Documents::class.java, AUTHORITY)
        return DocumentFolder(ApplicationProvider.getApplicationContext<Context>(), tree)
    }

    @Test
    fun `a whole answer says what is there, and what has gone`() {
        val folder = folder()
        assertEquals(setOf(id("here.json")), folder.list())
        assertFalse(folder.delete(id("here.json")))
        assertTrue("already removed by someone else", folder.delete(id("gone.json")))
    }

    @Test
    fun `an answer still loading, or in error, says nothing`() {
        for (extras in listOf(
            Bundle().apply { putBoolean(DocumentsContract.EXTRA_LOADING, true) },
            Bundle().apply { putString(DocumentsContract.EXTRA_ERROR, "offline") },
        )) {
            val folder = folder(extras)
            assertNull(folder.list())
            assertFalse("taken as gone on half an answer", folder.delete(id("gone.json")))
        }
    }

    private companion object {
        const val AUTHORITY = "test.documents"
        var answer: Bundle = Bundle.EMPTY
    }
}
