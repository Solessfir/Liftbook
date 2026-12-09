package app.liftbook.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import app.liftbook.data.markdown.LiftbookMarkdown
import java.time.LocalDate

/**
 * Keeps program.md and one file per ISO week up to date in a folder the user picked once.
 * Markdown is a projection: the DB stays the source of truth, these files are a readable backup.
 */
class BackupWriter(
    private val context: Context,
    private val transfer: TransferRepository,
    private val settings: SettingsStore,
) {
    /** Writes the program and recent weeks, or every week when [all]. Returns false if no folder is set or it failed. */
    suspend fun write(all: Boolean = false, today: LocalDate = LocalDate.now()): Boolean {
        val folder = settings.backupFolderNow()?.let(Uri::parse) ?: return false
        return try {
            val existing = children(folder)
            put(folder, existing, "program.md", LiftbookMarkdown.write(transfer.programDoc()))
            // Old weeks rarely change; history edits there are picked up by the next full write.
            val weeks = transfer.weekDocs(if (all) null else today.minusWeeks(2))
            for (week in weeks) put(folder, existing, "${week.week}.md", LiftbookMarkdown.write(week))
            true
        } catch (e: Exception) {
            // A revoked or deleted folder must never break the app; the next pick fixes it.
            Log.w(TAG, "Backup failed", e)
            false
        }
    }

    private fun children(tree: Uri): Map<String, Uri> {
        val parent = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val result = HashMap<String, Uri>()
        context.contentResolver.query(
            parent,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                result[c.getString(1)] = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
            }
        }
        return result
    }

    private fun put(tree: Uri, existing: Map<String, Uri>, name: String, text: String) {
        val resolver = context.contentResolver
        val uri = existing[name] ?: DocumentsContract.createDocument(
            resolver,
            DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)),
            "text/markdown",
            name,
        ) ?: return
        resolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
    }

    private companion object {
        const val TAG = "LiftbookBackup"
    }
}
