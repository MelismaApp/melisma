package com.melisma.app.lyrics.romanize

import android.util.Log
import com.atilika.kuromoji.buffer.StringValueMapBuffer
import com.atilika.kuromoji.buffer.TokenInfoBuffer
import com.atilika.kuromoji.buffer.WordIdMap
import com.atilika.kuromoji.dict.CharacterDefinitions
import com.atilika.kuromoji.dict.ConnectionCosts
import com.atilika.kuromoji.dict.InsertedDictionary
import com.atilika.kuromoji.dict.TokenInfoDictionary
import com.atilika.kuromoji.dict.UnknownDictionary
import com.atilika.kuromoji.ipadic.Tokenizer
import com.atilika.kuromoji.trie.DoubleArrayTrie
import com.atilika.kuromoji.util.ResourceResolver
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * The Japanese dictionary, read from files rather than held in memory.
 *
 * Kuromoji copies all of it onto the heap, which is 28 MB of the 192 a television gives an app, and
 * loading it stood still for seconds while room was made. Mapped from a file it is the system's to
 * keep or drop as it likes, and there is nothing to load. The files have to be unpacked from the app
 * once, into [dir].
 *
 * Its buffers are private and it can only fill them from a stream, so each is made from an empty one
 * and then given the real thing.
 */
internal object JapaneseDictionary {

    private const val TAG = "JapaneseDictionary"
    private const val RESOURCES = "/com/atilika/kuromoji/ipadic/"

    /** Named for the version, so that a new one is unpacked afresh. */
    private const val UNPACKED = "kuromoji-0.9.0"

    /** Over [dir], or on the heap when there is none, it is full, or a file is not what it should be. */
    fun tokenizer(dir: File?): Tokenizer? {
        if (dir != null) {
            val unpacked = File(dir, UNPACKED)
            runCatching { return Mapped(unpacked).build() }.onFailure {
                Log.w(TAG, "could not map the dictionary", it)
                unpacked.deleteRecursively()
            }
        }
        return runCatching { Tokenizer() }.getOrNull()
    }

    private class Mapped(private val dir: File) : Tokenizer.Builder() {

        private val resources = ResourceResolver { resource(it) }

        /** What the one this replaces does, with the four large tables mapped. */
        override fun loadDictionaries() {
            penalties = listOf(KANJI_LENGTH, KANJI_PENALTY, OTHER_LENGTH, OTHER_PENALTY)
            resolver = resources
            doubleArrayTrie = trie()
            connectionCosts = costs()
            tokenInfoDictionary = words()
            characterDefinitions = CharacterDefinitions.newInstance(resources)
            unknownDictionary = UnknownDictionary.newInstance(resources, characterDefinitions, totalFeatures)
            insertedDictionary = InsertedDictionary(totalFeatures)
        }

        private fun trie(): DoubleArrayTrie {
            val file = map(DoubleArrayTrie.DOUBLE_ARRAY_TRIE_FILENAME)
            val compact = file.get(0).toInt() != 0
            val nodes = file.getInt(1)
            val tail = file.getInt(5)
            val header = 9
            check(file.capacity() == header + nodes * 8 + tail * 2) { "the trie is ${file.capacity()} bytes" }
            return DoubleArrayTrie(compact).apply {
                set("baseBuffer", file.part(header, nodes * 4).asIntBuffer())
                set("checkBuffer", file.part(header + nodes * 4, nodes * 4).asIntBuffer())
                set("tailBuffer", file.part(header + nodes * 8, tail * 2).asCharBuffer())
            }
        }

        private fun costs(): ConnectionCosts {
            val file = map(ConnectionCosts.CONNECTION_COSTS_FILENAME)
            return ConnectionCosts(file.getInt(0), file.sized(4).asShortBuffer())
        }

        private fun words(): TokenInfoDictionary {
            val entries = map(TokenInfoDictionary.TOKEN_INFO_DICTIONARY_FILENAME).sized(0)
            // Its counts are taken from the start of the table as it is made.
            val start = ByteArray(COUNTS).also { entries.duplicate().get(it) }
            return TokenInfoDictionary().apply {
                set("tokenInfoBuffer", TokenInfoBuffer(sizedStream(start)).apply { set("buffer", entries) })
                set("stringValues", MappedStrings(map(TokenInfoDictionary.FEATURE_MAP_FILENAME).sized(0)))
                set("posValues", StringValueMapBuffer(resource(TokenInfoDictionary.POS_MAP_FILENAME)))
                set("wordIdMap", WordIdMap(resource(TokenInfoDictionary.TARGETMAP_FILENAME)))
            }
        }

        private fun map(name: String): MappedByteBuffer {
            val file = File(dir, name)
            if (!file.exists()) unpack(name, file)
            return RandomAccessFile(file, "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()) }
        }

        private fun unpack(name: String, to: File) {
            dir.mkdirs()
            val part = File(dir, "$name.part")
            FileOutputStream(part).use { out ->
                resource(name).use { it.copyTo(out, 1 shl 16) }
                // Before it has its name: one cut short by the power going would be taken for whole.
                out.fd.sync()
            }
            if (!part.renameTo(to)) throw IOException("could not name $to")
        }
    }

    /** The library's own reads the array behind its buffer, and a mapped file has none. */
    private class MappedStrings(private val strings: ByteBuffer) : StringValueMapBuffer(sizedStream(ByteArray(0))) {
        override fun get(key: Int): String {
            val at = strings.getInt(4 + key * 4)
            val bytes = ByteArray(strings.getShort(at).toInt())
            strings.duplicate().apply { position(at + 2) }.get(bytes)
            return String(bytes, Charsets.UTF_8)
        }
    }

    private fun resource(name: String): InputStream =
        Tokenizer::class.java.getResourceAsStream(RESOURCES + name) ?: throw IOException("no $name")

    private fun ByteBuffer.part(from: Int, length: Int): ByteBuffer =
        duplicate().apply { position(from); limit(from + length) }.slice()

    /** What follows the size written at [at], which has to be all that is left. */
    private fun ByteBuffer.sized(at: Int): ByteBuffer {
        val size = getInt(at)
        check(capacity() == at + 4 + size) { "$size bytes expected in ${capacity()}" }
        return part(at + 4, size)
    }

    private fun sizedStream(bytes: ByteArray): InputStream =
        ByteArrayInputStream(ByteBuffer.allocate(4 + bytes.size).putInt(bytes.size).put(bytes).array())

    private fun Any.set(name: String, value: Any) {
        javaClass.getDeclaredField(name).apply { isAccessible = true }.set(this, value)
    }

    private const val COUNTS = 64

    // The library's own, which it keeps to itself.
    private const val KANJI_LENGTH = 2
    private const val KANJI_PENALTY = 3000
    private const val OTHER_LENGTH = 7
    private const val OTHER_PENALTY = 1700
}
