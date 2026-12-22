package com.melisma.app.settings

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log

/**
 * [AutoBackup.Folder] over a document tree the user picked.
 *
 * A tree URI rather than a path, because that is the only way to keep writing to one folder without
 * asking for access to all of someone's storage — and the permission survives a reboot only because
 * it was taken persistently when the folder was chosen; see `SettingsSheet`.
 *
 * Every call answers rather than throws: the folder may have been deleted, or be on a card that has
 * been taken out, and none of that should reach the caller as an exception.
 */
internal class DocumentFolder(
    private val context: Context,
    private val tree: Uri,
) : AutoBackup.Folder {

    override fun list(): Set<String>? {
        val documents = DocumentsContract.buildChildDocumentsUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree),
        )
        return runCatching {
            context.contentResolver.query(
                documents,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null,
            )?.use { cursor ->
                // A cloud folder may answer with what it has so far, and a file missing from that is
                // not a file that has gone.
                val partial = cursor.extras?.let {
                    it.getBoolean(DocumentsContract.EXTRA_LOADING) || it.containsKey(DocumentsContract.EXTRA_ERROR)
                }
                if (partial == true) return null
                buildSet {
                    while (cursor.moveToNext()) cursor.getString(0)?.let { add(idFor(it)) }
                }
            }
        }.getOrElse {
            Log.w(TAG, "could not list the backup folder: ${it.message}")
            null
        }
    }

    override fun create(name: String): String? = runCatching {
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree),
        )
        DocumentsContract.createDocument(context.contentResolver, parent, "application/json", name)
            ?.let { idFor(DocumentsContract.getDocumentId(it)) }
    }.getOrElse {
        Log.w(TAG, "could not create a backup: ${it.message}")
        null
    }

    override fun fill(id: String, text: String): Boolean = runCatching {
        context.contentResolver.openOutputStream(Uri.parse(id))?.use { it.write(text.toByteArray()) } != null
    }.getOrElse {
        Log.w(TAG, "could not write the backup: ${it.message}")
        false
    }

    override fun delete(id: String): Boolean {
        val deleted = runCatching { DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(id)) }
            .onFailure { Log.w(TAG, "could not delete a backup: ${it.message}") }
            .getOrDefault(false)
        // Deleting a file the user already removed fails too, and so does one on a card that is
        // out. Only a folder that can be read can say which.
        return deleted || list()?.contains(id) == false
    }

    /** A document's address, always built the one way so that two of them can be compared. */
    private fun idFor(documentId: String): String =
        DocumentsContract.buildDocumentUriUsingTree(tree, documentId).toString()

    private companion object {
        const val TAG = "AutoBackup"
    }
}
