package com.melisma.app.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.R
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/**
 * The copy that takes itself.
 *
 * What matters here is not that a file appears — that is the folder's job — but what goes into it
 * and what deliberately does not: tokens only when there is something to protect them with, or when
 * someone has said in as many words that they want them in the clear.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoBackupTest {

    /** A folder in memory, so a test needs no document tree. */
    private class Memory : AutoBackup.Folder {
        val files = LinkedHashMap<String, String>()
        var refuse = false
        var undeletable = false
        var onWrite: () -> Unit = {}
        var unlistable = false
        override fun list(): Set<String>? = if (unlistable) null else files.keys.toSet()
        override fun create(name: String): String? {
            if (refuse) return null
            files[name] = ""
            return name
        }
        override fun fill(id: String, text: String): Boolean {
            files[id] = text
            onWrite()
            return true
        }
        override fun delete(id: String): Boolean {
            if (!undeletable) files.remove(id)
            return id !in files
        }
    }

    private lateinit var context: Context
    private lateinit var store: SettingsStore
    private val folder = Memory()
    private var clock = 1_800_000_000_000L

    /** What happens while the contents are being gathered, which is the slow part of a pass. */
    private var onGather: () -> Unit = {}

    /** The folders each pass asked to keep access to, besides the current one. */
    private val released = ArrayList<Set<String>>()

    private fun backup(folder: AutoBackup.Folder? = this.folder) = AutoBackup(
        settings = store,
        folder = { _ -> folder },
        contents = {
            onGather()
            AutoBackup.Contents(
                settings = mapOf("text_scale" to 1.2f),
                credentials = mapOf("sp_dc" to "a-fake-cookie"),
                lyrics = mapOf("abc.json" to "{}"),
            )
        },
        now = { clock },
        releaseExcept = { released += it },
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // No keystore in a unit test, so the wrapping is stood in for; the point under test is
        // what the backup does with a passphrase it can and cannot get back.
        store = SettingsStore(
            context,
            object : PassphraseVault.Crypto {
                override fun seal(plain: ByteArray) = plain.reversedArray()
                override fun open(sealed: ByteArray) = sealed.reversedArray()
            },
        )
        store.setBackupFolder("content://tree/backups")
        store.forgetBackupPassphrase()
        folder.files.clear()
        folder.refuse = false
    }

    @Test
    fun `no folder means nothing is written`() = runBlocking {
        store.setBackupFolder(null)
        assertEquals(AutoBackup.Outcome.NoFolder, backup().run())
        assertTrue(folder.files.isEmpty())
    }

    @Test
    fun `one copy a day, and no more`() = runBlocking {
        val backup = backup()
        assertTrue(backup.run() is AutoBackup.Outcome.Wrote)
        assertEquals(AutoBackup.Outcome.NotDue, backup.run())

        clock += 23 * 60 * 60 * 1000L
        assertEquals(AutoBackup.Outcome.NotDue, backup.run())

        clock += 2 * 60 * 60 * 1000L
        assertTrue(backup.run() is AutoBackup.Outcome.Wrote)
        assertEquals(2, folder.files.size)
    }

    @Test
    fun `the oldest copies go once there are too many`() = runBlocking {
        store.setBackupKeep(3)
        val backup = backup()
        repeat(5) {
            backup.run(force = true)
            clock += 60_000
        }
        assertEquals(3, folder.files.size)
    }

    @Test
    fun `tokens are left out rather than written in the clear by accident`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(false)
        // Nothing saved to encrypt them with.
        val outcome = backup().run(force = true) as AutoBackup.Outcome.Wrote
        assertEquals(AutoBackup.Tokens.LEFT_OUT, outcome.tokens)

        val written = folder.files.values.single()
        assertFalse("a token reached the file", written.contains("a-fake-cookie"))
        assertFalse(SettingsBackup.holdsCredentials(written))
    }

    @Test
    fun `a saved passphrase puts them in, encrypted`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(false)
        assertTrue(store.rememberBackupPassphrase("a-long-enough-passphrase"))

        val outcome = backup().run(force = true) as AutoBackup.Outcome.Wrote
        assertEquals(AutoBackup.Tokens.ENCRYPTED, outcome.tokens)

        val written = folder.files.values.single()
        assertTrue(SettingsBackup.holdsCredentials(written))
        assertFalse("the token is in the file as itself", written.contains("a-fake-cookie"))

        // And it opens with that passphrase, which is the point of keeping it.
        val restored = SettingsBackup.read(written, "a-long-enough-passphrase")
        assertTrue(restored is SettingsBackup.Restore.Ready)
        assertEquals("a-fake-cookie", (restored as SettingsBackup.Restore.Ready).credentials["sp_dc"])
    }

    @Test
    fun `asked for plainly, the tokens go in plainly`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)
        assertEquals(store.current.backupFolder, store.current.backupPlainFolder)

        backup().run(force = true)

        val written = folder.files.values.single()
        assertTrue("the token is not in the file", written.contains("a-fake-cookie"))
        // Nothing will ask for a passphrase for a file like this, and reading it needs none.
        assertFalse(SettingsBackup.holdsCredentials(written))
        val restored = SettingsBackup.read(written)
        assertEquals(
            "a-fake-cookie",
            (restored as SettingsBackup.Restore.Ready).credentials["sp_dc"],
        )
    }

    @Test
    fun `permission to write them plainly does not follow the user to another folder`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)

        // Somewhere else — a folder a cloud app syncs, for all the app knows.
        store.setBackupFolder("content://tree/somewhere-else")

        assertNull("the consent came along", store.current.backupPlainFolder)
        backup().run(force = true)
        val written = folder.files.values.single()
        assertFalse("tokens went in plainly to a folder nobody approved", written.contains("a-fake-cookie"))
    }

    @Test
    fun `a restored backup cannot grant plain tokens for this phone's folder`() = runBlocking {
        store.setBackupTokens(false)
        // What a file from a phone that used plain tokens carries.
        store.restore(
            settings = mapOf(
                SettingsStore.KEY_BACKUP_TOKENS to true,
                SettingsStore.KEY_BACKUP_PLAIN_FOLDER to "content://tree/their-folder",
            ),
            credentials = emptyMap(),
        )

        assertFalse("a file switched them on", store.current.backupTokens)
        assertNull("their consent landed here", store.current.backupPlainFolder)

        backup().run(force = true)
        val written = folder.files.values.single()
        assertFalse(written.contains("a-fake-cookie"))
    }

    @Test
    fun `switching tokens off takes back the leave to write them plainly`() {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)
        store.setBackupTokens(false)
        store.setBackupTokens(true)
        assertNull(store.current.backupPlainFolder)
    }

    @Test
    fun `a folder gone back to still has its old copies counted`() = runBlocking {
        store.setBackupKeep(1)
        backup().run()
        store.setBackupFolder(null)
        store.setBackupFolder("content://tree/backups")
        backup().run()
        assertEquals(1, folder.files.size)
    }

    @Test
    fun `a passphrase that cannot be read just now is kept, and no copy goes without it`() = runBlocking {
        var busy = false
        val store = SettingsStore(
            context,
            object : PassphraseVault.Crypto {
                override fun seal(plain: ByteArray) = plain
                override fun open(sealed: ByteArray) = if (busy) error("keystore busy") else sealed
            },
        )
        this@AutoBackupTest.store = store
        store.setBackupTokens(true)
        store.rememberBackupPassphrase("a-long-enough-passphrase")

        busy = true
        assertTrue(backup().run() is AutoBackup.Outcome.Failed)
        assertTrue(folder.files.isEmpty())

        busy = false
        assertEquals(AutoBackup.Tokens.ENCRYPTED, (backup().run() as AutoBackup.Outcome.Wrote).tokens)
    }

    @Test
    fun `permission taken back while the copy is gathered is honoured`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)
        onGather = { store.setBackupTokensPlain(false) }

        val outcome = backup().run(force = true) as AutoBackup.Outcome.Wrote

        assertEquals(AutoBackup.Tokens.LEFT_OUT, outcome.tokens)
        assertFalse(folder.files.values.single().contains("a-fake-cookie"))
    }

    @Test
    fun `permission taken back while the file is written takes the file with it`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)
        folder.onWrite = { store.setBackupTokens(false) }

        val outcome = backup().run(force = true) as AutoBackup.Outcome.Wrote

        assertEquals(AutoBackup.Tokens.NOT_ASKED_FOR, outcome.tokens)
        assertFalse(folder.files.values.single().contains("a-fake-cookie"))
    }

    @Test
    fun `a copy that should not hold tokens and cannot be deleted is owned up to`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)
        folder.undeletable = true
        folder.onWrite = { store.setBackupTokens(false) }

        val outcome = backup().run(force = true) as AutoBackup.Outcome.Failed

        assertTrue(outcome.reason.contains(folder.files.keys.single()))
        assertEquals(folder.files.keys.toList(), store.current.backupLeftovers)

        // Tried again on the next pass, and forgotten once it is gone.
        folder.undeletable = false
        folder.onWrite = {}
        backup().run()
        assertTrue(store.current.backupLeftovers.isEmpty())
        assertFalse(folder.files.values.any { it.contains("a-fake-cookie") })
    }

    @Test
    fun `leaving a folder as tokens are written there still deletes them`() = runBlocking {
        store.setBackupTokens(true)
        store.setBackupTokensPlain(true)
        folder.undeletable = true
        folder.onWrite = { store.setBackupFolder(null) }

        backup().run(force = true)

        // No folder is in use, and it is still said, and access to the old one is still held.
        assertEquals(1, store.current.backupLeftovers.size)
        assertEquals(setOf("content://tree/backups"), released.last())

        folder.undeletable = false
        backup().run()
        assertTrue(folder.files.isEmpty())
        assertTrue(store.current.backupLeftovers.isEmpty())
        assertTrue("access was kept for nothing", released.last().isEmpty())
    }

    @Test
    fun `a leftover the user dealt with can be dismissed`() {
        store.noteUnfinishedBackup(AutoBackup.Unfinished("tree", "id", "name.json", stuck = true))
        assertEquals(listOf("name.json"), store.current.backupLeftovers)
        store.forgetBackupLeftovers()
        assertTrue(store.current.backupLeftovers.isEmpty())
    }

    @Test
    fun `a copy cut short is removed, and never counted as one`() = runBlocking {
        store.setBackupKeep(1)
        backup().run(force = true)
        val good = folder.files.keys.single()

        // The process dies part-way through the next.
        clock += 60_000
        folder.onWrite = { throw kotlinx.coroutines.CancellationException("killed") }
        runCatching { backup().run(force = true) }
        assertTrue("the good copy went for a broken one", good in folder.files)
        assertEquals(2, folder.files.size)

        folder.onWrite = {}
        backup().run()
        assertEquals(listOf(good), folder.files.keys.toList())
    }

    @Test
    fun `copies from before a reinstall are not rotated away`() = runBlocking {
        store.setBackupKeep(1)
        // Exactly what this writes, but by an install that is gone.
        val theirs = AutoBackup.nameFor(clock - 86_400_000)
        folder.files[theirs] = "the one worth keeping"

        repeat(2) { backup().run(force = true) }

        assertTrue(theirs in folder.files)
        assertEquals(2, folder.files.size)
    }

    @Test
    fun `a copy whose record was not saved is not called one, and costs nothing older`() = runBlocking {
        var full = false
        val failing = object : android.content.ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences {
                val real = super.getSharedPreferences(name, mode)
                return object : android.content.SharedPreferences by real {
                    override fun edit(): android.content.SharedPreferences.Editor {
                        val editor = real.edit()
                        return object : android.content.SharedPreferences.Editor by editor {
                            override fun commit() = editor.commit() && !full
                        }
                    }
                }
            }
        }
        val settings = SettingsStore(failing)
        settings.setBackupFolder("content://tree/backups")
        settings.setBackupKeep(1)
        val backup = AutoBackup(
            settings = settings,
            folder = { folder },
            contents = { AutoBackup.Contents(emptyMap(), emptyMap(), emptyMap()) },
            now = { clock },
        )
        backup.run(force = true)
        val good = folder.files.keys.toList()
        val writtenAt = settings.current.backupAtMs
        clock += 60_000
        folder.onWrite = { full = true }

        assertTrue(backup.run(force = true) is AutoBackup.Outcome.Failed)

        assertEquals(good, folder.files.keys.toList())
        assertEquals(good, settings.finishedBackups)
        assertEquals(writtenAt, settings.current.backupAtMs)
    }

    @Test
    fun `a folder that cannot be read has nothing deleted from it`() = runBlocking {
        store.setBackupKeep(1)
        folder.unlistable = true
        repeat(2) { backup().run(force = true) }
        assertEquals(2, folder.files.size)

        // And the record survives, so they are cleared once it can be.
        folder.unlistable = false
        backup().run(force = true)
        assertEquals(1, folder.files.size)
    }

    @Test
    fun `choosing a folder alone sends no lyrics and no tokens to it`() = runBlocking {
        val outcome = backup().run() as AutoBackup.Outcome.Wrote
        assertEquals(AutoBackup.Tokens.NOT_ASKED_FOR, outcome.tokens)
        assertFalse(folder.files.values.single().contains("abc.json"))
    }

    @Test
    fun `a passphrase that did not reach the disk is not called saved`() {
        val real = context.getSharedPreferences("vault-full", Context.MODE_PRIVATE)
        val crypto = object : PassphraseVault.Crypto {
            override fun seal(plain: ByteArray) = plain
            override fun open(sealed: ByteArray) = sealed
        }
        PassphraseVault(real, crypto).remember("the-earlier-passphrase")
        // Changes the copy in memory and then fails, as a full disk does.
        val full = object : android.content.SharedPreferences by real {
            override fun edit(): android.content.SharedPreferences.Editor {
                val editor = real.edit()
                return object : android.content.SharedPreferences.Editor by editor {
                    override fun putString(key: String?, value: String?) = apply { editor.putString(key, value) }
                    override fun commit(): Boolean {
                        editor.commit()
                        return false
                    }
                }
            }
        }

        val vault = PassphraseVault(full, crypto)
        assertFalse(vault.remember("a-newer-passphrase"))
        assertEquals("the-earlier-passphrase", vault.remembered())
    }

    @Test
    fun `a new folder does not wait a day for its first copy`() = runBlocking {
        val backup = backup()
        backup.run()
        store.setBackupFolder("content://tree/somewhere-else")
        assertTrue(backup.run() is AutoBackup.Outcome.Wrote)

        // Nor does one switched off and on again.
        store.setBackupFolder(null)
        store.setBackupFolder("content://tree/somewhere-else")
        assertTrue(backup.run() is AutoBackup.Outcome.Wrote)

        // Picking the folder already in use changes nothing.
        store.setBackupFolder("content://tree/somewhere-else")
        assertEquals(AutoBackup.Outcome.NotDue, backup.run())
    }

    @Test
    fun `a folder chosen as a copy lands gets one of its own`() = runBlocking {
        folder.onWrite = { store.setBackupFolder("content://tree/somewhere-else") }

        assertTrue(backup().run() is AutoBackup.Outcome.Wrote)

        assertEquals("one for each folder", 2, folder.files.size)
        assertEquals(clock, store.current.backupAtMs)
    }

    @Test
    fun `a clock set back does not cost the copy just written`() = runBlocking {
        store.setBackupKeep(1)
        val backup = backup()
        backup.run(force = true)
        clock -= 3 * 60 * 60 * 1000L

        val outcome = backup.run(force = true) as AutoBackup.Outcome.Wrote

        assertEquals(listOf(outcome.name), folder.files.keys.toList())
    }

    @Test
    fun `copies written in the same second are all kept, and all rotated`() = runBlocking {
        store.setBackupKeep(3)
        val backup = backup()
        repeat(3) { backup.run(force = true) }
        assertEquals(3, folder.files.size)
        backup.run(force = true)
        assertEquals(3, folder.files.size)
    }

    @Test
    fun `a failure is kept for the sheet to show, until a copy is written`() = runBlocking {
        folder.refuse = true
        val outcome = backup().run() as AutoBackup.Outcome.Failed
        assertEquals(outcome.reason, store.current.backupFailure)

        folder.refuse = false
        assertTrue(backup().run() is AutoBackup.Outcome.Wrote)
        assertNull(store.current.backupFailure)
    }

    @Test
    fun `contents that cannot be gathered are a failure, not a crash`() = runBlocking {
        onGather = { error("the disk is unreadable") }
        assertEquals(AutoBackup.Outcome.Failed("the disk is unreadable"), backup().run())
    }

    @Test
    fun `Android's own backup leaves this install's folder behind`() {
        store.setBackupTokensPlain(true)
        val shared = context.getSharedPreferences("melisma", Context.MODE_PRIVATE).all.keys
        assertTrue("$shared", shared.none { it in SettingsStore.LOCAL_ONLY_KEYS })

        // Every section that carries preferences has to leave the device file out by name.
        for ((rules, sections) in listOf(R.xml.backup_rules to 1, R.xml.data_extraction_rules to 2)) {
            val parser = context.resources.getXml(rules)
            var left = 0
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "exclude" &&
                    parser.getAttributeValue(null, "path") == "${SettingsStore.DEVICE_FILE}.xml"
                ) {
                    left++
                }
            }
            assertEquals(sections, left)
        }
    }

    @Test
    fun `two runs at once write one copy, not two halves of one`() = runBlocking {
        val backup = backup()
        val both = kotlinx.coroutines.coroutineScope {
            listOf(
                async(kotlinx.coroutines.Dispatchers.IO) { backup.run() },
                async(kotlinx.coroutines.Dispatchers.IO) { backup.run() },
            ).map { it.await() }
        }

        assertEquals(1, both.count { it is AutoBackup.Outcome.Wrote })
        assertEquals(1, both.count { it == AutoBackup.Outcome.NotDue })
        assertEquals(1, folder.files.size)
    }

    @Test
    fun `the lyrics can be left out to keep the file small`() = runBlocking {
        store.setBackupLyrics(false)
        backup().run(force = true)
        assertFalse(folder.files.values.single().contains("abc.json"))

        store.setBackupLyrics(true)
        clock += 60_000
        backup().run(force = true)
        assertTrue(folder.files.values.last().contains("abc.json"))
    }

    @Test
    fun `a folder that will not take the file is reported, not thrown`() = runBlocking {
        folder.refuse = true
        val outcome = backup().run(force = true)
        assertTrue(outcome is AutoBackup.Outcome.Failed)
        // And the day is not marked as done, so the next open tries again.
        assertEquals(0L, store.current.backupAtMs)
    }

    @Test
    fun `a folder that has gone is reported too`() = runBlocking {
        val outcome = backup(folder = null).run(force = true)
        assertTrue(outcome is AutoBackup.Outcome.Failed)
    }

    @Test
    fun `somebody else's file in the folder is not rotated away`() = runBlocking {
        store.setBackupKeep(1)
        // Names that start the same way but are not ours, including a folder of that name.
        folder.files["melisma-backup-notes.json"] = "mine"
        folder.files["melisma-backup-20261221.json"] = "mine too"
        folder.files["melisma-backup-not-a-date.json"] = "and mine"

        backup().run(force = true)
        clock += 60_000
        backup().run(force = true)

        assertTrue(folder.files.containsKey("melisma-backup-notes.json"))
        assertTrue(folder.files.containsKey("melisma-backup-20261221.json"))
        assertTrue(folder.files.containsKey("melisma-backup-not-a-date.json"))
        assertEquals("theirs, and the one kept", 4, folder.files.size)
    }

    @Test
    fun `what belongs to this install never travels in a backup`() {
        store.setBackupFolder("content://tree/backups")
        assertTrue(store.rememberBackupPassphrase("a-long-enough-passphrase"))

        val settings = store.exportableSettings()
        val credentials = store.exportableCredentials()

        assertFalse(settings.containsKey(SettingsStore.KEY_BACKUP_FOLDER))
        assertFalse(settings.containsKey(SettingsStore.KEY_BACKUP_AT))
        assertFalse("the wrapped passphrase was exported", credentials.containsKey("backup_passphrase"))
    }

    @Test
    fun `restoring does not take away a working folder or passphrase`() {
        store.setBackupFolder("content://tree/mine")
        store.rememberBackupPassphrase("a-long-enough-passphrase")

        // A file written by an older build, carrying another install's local values.
        store.restore(
            settings = mapOf(
                SettingsStore.KEY_BACKUP_FOLDER to "content://tree/somebody-elses",
                SettingsStore.KEY_BACKUP_AT to 123L,
            ),
            credentials = mapOf("backup_passphrase" to "another-phone's-bytes"),
        )

        assertEquals("content://tree/mine", store.current.backupFolder)
        assertEquals(0L, store.current.backupAtMs)
        assertEquals("a-long-enough-passphrase", store.rememberedBackupPassphrase())
    }

    @Test
    fun `a malformed encrypted marker is refused, not thrown`() {
        val text = """{"format":"melisma-settings","version":1,"settings":{},"credentials":{"encrypted":{}}}"""
        assertEquals(SettingsBackup.Restore.NotABackup, SettingsBackup.read(text))
        assertFalse(SettingsBackup.holdsCredentials(text))
    }

    @Test
    fun `the file name sorts by when it was written`() {
        val first = AutoBackup.nameFor(1_800_000_000_000L)
        val later = AutoBackup.nameFor(1_800_000_000_000L + 86_400_000)
        assertTrue(first < later)
        assertTrue(first.startsWith(AutoBackup.PREFIX))
        assertTrue(first.endsWith(AutoBackup.SUFFIX))
    }

    @Test
    fun `a kept passphrase survives being read back, and can be forgotten`() {
        val prefs = context.getSharedPreferences("vault-test", Context.MODE_PRIVATE)
        // The device's keystore is not available to a unit test, so the sealing is stood in for.
        val vault = PassphraseVault(
            prefs,
            object : PassphraseVault.Crypto {
                override fun seal(plain: ByteArray) = plain.reversedArray()
                override fun open(sealed: ByteArray) = sealed.reversedArray()
            },
        )

        assertNull(vault.remembered())
        assertTrue(vault.remember("a-long-enough-passphrase"))
        assertTrue(vault.isRemembered)
        assertEquals("a-long-enough-passphrase", vault.remembered())

        vault.forget()
        assertFalse(vault.isRemembered)
        assertNull(vault.remembered())
    }

    @Test
    fun `a passphrase this phone can no longer open is dropped rather than retried`() {
        val prefs = context.getSharedPreferences("vault-lost", Context.MODE_PRIVATE)
        var working = true
        val vault = PassphraseVault(
            prefs,
            object : PassphraseVault.Crypto {
                override fun seal(plain: ByteArray) = plain
                // What a keystore key thrown away by a restore or a lock-screen change looks like.
                override fun open(sealed: ByteArray) = if (working) sealed else null
            },
        )
        vault.remember("a-long-enough-passphrase")

        working = false
        assertNull(vault.remembered())
        assertFalse("the useless copy was kept", vault.isRemembered)
    }
}
