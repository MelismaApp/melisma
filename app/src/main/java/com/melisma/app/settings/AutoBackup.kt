package com.melisma.app.settings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * A copy of the settings, kept in a folder the user chose, written once a day.
 *
 * The app has no server, so a backup is the only thing standing between a reinstall and starting
 * again — and a backup nobody remembers to take is not one. This takes it: when the app is opened
 * and a day has passed, a file is written beside the last few, oldest first out.
 *
 * Deliberately not a scheduled job. A daily alarm would wake the phone for an app that was not
 * being used, which is a cost out of all proportion to writing one small file; the same argument
 * as [LyricsCache.sweepIfDue]. The consequence is honest and worth stating: someone who does not
 * open the app for a month has a month-old copy.
 */
internal class AutoBackup(
    private val settings: SettingsStore,
    /** The folder named by the settings, or null when it cannot be reached. */
    private val folder: (String) -> Folder?,
    /** What goes in: settings always, and the rest as the settings say. */
    private val contents: suspend () -> Contents,
    private val now: () -> Long = System::currentTimeMillis,
    /**
     * Give up access to every folder but the current one and those named. Called only between
     * passes: a copy on its way into a folder just left has to be deletable until it is dealt with.
     */
    private val releaseExcept: (Set<String>) -> Unit = {},
) {

    /** A folder of backups, as much of one as this needs to know about. */
    interface Folder {
        /** The ids of the files there, or null when that cannot be told. */
        fun list(): Set<String>?

        /** Make an empty file, and answer with its id. */
        fun create(name: String): String?
        fun fill(id: String, text: String): Boolean

        /** Whether the file is known to be gone afterwards. */
        fun delete(id: String): Boolean
    }

    /**
     * A file begun and not yet a backup: still being written, or to be deleted.
     *
     * Noted before a byte goes in, so one cut short by the process dying is found and removed on
     * the next pass rather than taken for a copy. [stuck] once deleting it has failed.
     */
    data class Unfinished(val folder: String, val id: String, val name: String, val stuck: Boolean = false)

    class Contents(
        val settings: Map<String, Any?>,
        val credentials: Map<String, Any?>,
        val lyrics: Map<String, String>,
    )

    /** What a pass did, for the row in the sheet to say. */
    sealed interface Outcome {
        data object NotDue : Outcome
        data object NoFolder : Outcome
        data class Wrote(val name: String, val removed: Int, val tokens: Tokens) : Outcome
        data class Failed(val reason: String) : Outcome
    }

    /** What became of the tokens in a copy: what was written, not what the settings say since. */
    enum class Tokens { NOT_ASKED_FOR, LEFT_OUT, ENCRYPTED, PLAIN }

    /** What the user allows at one moment: which folder, and how the tokens may go into it. */
    private data class Terms(val folder: String, val tokens: Tokens, val passphrase: String?) {
        val carriesTokens get() = tokens == Tokens.PLAIN || tokens == Tokens.ENCRYPTED
    }

    private fun termsNow(): Terms? {
        val current = settings.current
        val folder = current.backupFolder ?: return null
        // Only for the folder it was given for. A folder chosen since has nobody's permission to
        // hold credentials in the open.
        val plain = current.backupPlainFolder == folder
        val passphrase = if (current.backupTokens && !plain) settings.rememberedBackupPassphrase() else null
        val tokens = when {
            !current.backupTokens -> Tokens.NOT_ASKED_FOR
            plain -> Tokens.PLAIN
            passphrase != null -> Tokens.ENCRYPTED
            // Nothing to protect them with, and nobody has said to write them bare.
            else -> Tokens.LEFT_OUT
        }
        return Terms(folder, tokens, passphrase)
    }

    /**
     * Write today's copy if one is due.
     *
     * Failure is reported rather than thrown: a folder the user has since deleted, or a card that
     * has been taken out, must not stop the app opening.
     */
    suspend fun run(force: Boolean = false): Outcome = withContext(Dispatchers.IO) {
        // One at a time. Process start and the activity opening both ask, and so does a second tap
        // on "Write one now" — without this they can each pass the due check before either has
        // recorded a success, and then write over one another.
        gate.withLock {
            settings.unfinishedBackups.forEach(::discard)
            val at = now()
            val current = settings.current
            val outcome = when {
                current.backupFolder == null -> Outcome.NoFolder
                !force && at - current.backupAtMs in 0 until INTERVAL_MS -> Outcome.NotDue
                else -> write(at)
            }
            releaseExcept(settings.unfinishedBackups.mapTo(HashSet()) { it.folder })
            outcome
        }
    }

    /** Delete a file that is not to be a backup, and remember it for the next pass if it will not go. */
    private fun discard(file: Unfinished): Boolean {
        val gone = folder(file.folder)?.delete(file.id) == true
        if (gone) settings.forgetUnfinishedBackup(file.id) else settings.noteUnfinishedBackup(file.copy(stuck = true))
        return gone
    }

    /**
     * Write a copy on the terms that hold when it lands, not the ones that held when it began.
     *
     * Gathering the lyrics takes long enough for the user to change folder or take the tokens back
     * out, so the terms are read again just before the file is written and again just after. A copy
     * whose tokens are no longer allowed is deleted and written afresh.
     */
    private suspend fun write(at: Long): Outcome {
        repeat(ATTEMPTS) {
            val terms = termsNow() ?: return Outcome.NoFolder
            // Saved, and unreadable for the moment. Copies without the tokens would in time push out
            // the ones that have them.
            if (terms.tokens == Tokens.LEFT_OUT && settings.backupPassphraseRemembered) {
                return failed(terms, "the saved passphrase could not be read just now")
            }
            val text = try {
                textFor(terms)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return failed(terms, e.message ?: "could not build the backup")
            }
            if (termsNow() != terms) return@repeat

            val target = folder(terms.folder) ?: return failed(terms, "that folder is no longer reachable")
            val name = nameFor(at)
            val id = target.create(name) ?: return failed(terms, "could not write to that folder")
            val file = Unfinished(terms.folder, id, name)
            // Without the note, a copy cut short would never be known for what it is.
            if (!settings.noteUnfinishedBackup(file)) {
                discard(file)
                return failed(terms, "this phone is out of space")
            }
            if (!target.fill(id, text)) {
                discard(file)
                return failed(terms, "could not write to that folder")
            }

            if (terms.carriesTokens && termsNow() != terms) {
                if (discard(file)) return@repeat
                return Outcome.Failed("$name was written as you changed what goes in it, and could not be deleted")
            }
            if (!settings.finishBackup(terms.folder, id, at)) {
                // On disk it is still unfinished, and the next start would delete it. Better gone
                // now and said than called a backup.
                if (settings.current.backupFolder == terms.folder) {
                    discard(file)
                    return failed(terms, "this phone is out of space")
                }
                // A copy in the old folder is not one in the new.
                settings.forgetUnfinishedBackup(id)
                return@repeat
            }
            return Outcome.Wrote(name, rotate(target, terms.folder), terms.tokens)
        }
        return Outcome.Failed("the backup settings changed while it was being written")
    }

    private fun failed(terms: Terms, reason: String): Outcome {
        settings.noteBackupFailure(terms.folder, reason)
        return Outcome.Failed(reason)
    }

    private suspend fun textFor(terms: Terms): String {
        val what = contents()
        return SettingsBackup.write(
            settings = what.settings,
            credentials = if (terms.carriesTokens) what.credentials else emptyMap(),
            passphrase = terms.passphrase,
            lyrics = what.lyrics.takeIf { settings.current.backupLyrics }.orEmpty(),
            plainCredentials = terms.tokens == Tokens.PLAIN,
        )
    }

    /**
     * Keep the last few copies, and say how many went.
     *
     * Only ones this install finished writing, by its own record and never by name. After a
     * reinstall the folder still holds the copies the user came back for, and counting those as
     * ours would let the first automatic one, with nothing in it yet, push out the last good one.
     */
    private fun rotate(target: Folder, uri: String): Int {
        val there = target.list() ?: return 0
        val ours = settings.finishedBackups.filter { it in there }
        val extra = (ours.size - settings.current.backupKeep.coerceAtLeast(1)).coerceAtLeast(0)
        val gone = ours.take(extra).filter(target::delete)
        settings.keepFinishedBackups(uri, ours - gone.toSet())
        return gone.size
    }

    private val gate = Mutex()

    companion object {
        private val INTERVAL_MS = TimeUnit.DAYS.toMillis(1)
        const val PREFIX = "melisma-backup-"
        const val SUFFIX = ".json"

        private const val ATTEMPTS = 3

        /**
         * `melisma-backup-20261221-190432Z-3f9a01bc.json`.
         *
         * In UTC, so the names still sort by age when the clocks go back or the phone changes time
         * zone, and with a random end so two copies in one second do not clash.
         */
        fun nameFor(atMs: Long): String {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .format(Date(atMs))
            return "$PREFIX${stamp}Z-%08x$SUFFIX".format(Locale.US, Random.nextInt())
        }
    }
}
