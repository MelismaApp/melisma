package com.melisma.app.settings

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Settings from a phone to a television, over the network they share.
 *
 * The television listens and shows an [Invitation] as a QR code; the phone reads it and sends one
 * message. The key is made for that one code and travels only by being looked at, so nothing on the
 * network can read what is sent, send anything in its place, or make the television accept it.
 */
internal object Transfer {

    /** Far more than settings and corrections need. Read before anything is known of the sender. */
    const val MAX_BYTES = 4 * 1024 * 1024

    private const val MAGIC = 0x4D4C5331
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val QUIET_MS = 5_000
    private const val WHOLE_MS = 20_000L
    private const val ACCEPT_POLL_MS = 500

    /** What each message is, authenticated with it, so one cannot be played back as the other. */
    private const val SETTINGS = "melisma settings"
    private const val RECEIVED = "melisma received"

    /** Where the television is listening, and the key it will accept. The whole of the QR code. */
    class Invitation(val address: InetAddress, val port: Int, val key: ByteArray) {

        fun encode(): String = listOf(
            PREFIX,
            address.hostAddress,
            port.toString(),
            Base64.getUrlEncoder().withoutPadding().encodeToString(key),
        ).joinToString(":")

        companion object {
            private const val PREFIX = "melisma-tv1"

            /**
             * Null for anything but a code of ours pointing at a home network. The address is the
             * one place tokens are about to go, and a code can be printed by anybody.
             */
            fun decode(text: String): Invitation? {
                val parts = text.trim().split(':')
                if (parts.size != 4 || parts[0] != PREFIX) return null
                val octets = parts[1].split('.').map { it.toIntOrNull()?.takeIf { n -> n in 0..255 } ?: return null }
                if (octets.size != 4) return null
                // From the numbers, never the text: a name would be looked up.
                val address = InetAddress.getByAddress(ByteArray(4) { octets[it].toByte() })
                if (!address.isSiteLocalAddress) return null
                val port = parts[2].toIntOrNull()?.takeIf { it in 1..65_535 } ?: return null
                val key = runCatching { Base64.getUrlDecoder().decode(parts[3]) }.getOrNull()
                    ?.takeIf { it.size == KEY_BYTES } ?: return null
                return Invitation(address, port, key)
            }
        }
    }

    /**
     * The television's end: listens on [address] alone, from being made until it is closed.
     */
    class Receiver(address: InetAddress) : Closeable {

        private val server = ServerSocket().apply {
            soTimeout = ACCEPT_POLL_MS
            bind(InetSocketAddress(address, 0), 1)
        }

        val invitation = Invitation(
            address,
            server.localPort,
            ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) },
        )

        /**
         * The first message sealed with this code's key that [apply] could use, or null once closed or
         * no longer [wanted]. Anything else that connects is dropped without a word. Blocks.
         *
         * The phone is told it worked only after [apply] has returned true, so it never hears so of
         * settings the television then did not take.
         */
        fun receive(wanted: () -> Boolean = { true }, apply: (String) -> Boolean): String? {
            while (wanted() && !server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: IOException) {
                    return null
                }
                val text = try {
                    socket.use { connection ->
                        val received = read(connection, invitation.key, SETTINGS)
                        // Asked again: whoever was waiting may have gone while this was arriving, and
                        // what they called off must not change anything.
                        received.takeIf { wanted() && apply(it) }?.also {
                            // Applied, whether or not the phone is still there to hear it.
                            runCatching { write(connection, invitation.key, RECEIVED, "") }
                        }
                    }
                } catch (_: IOException) {
                    null
                } catch (_: GeneralSecurityException) {
                    null
                }
                if (text != null) return text
            }
            return null
        }

        override fun close() = server.close()
    }

    /** The phone's end. Returns once the television has said it has [text]; throws otherwise. Blocks. */
    fun send(invitation: Invitation, text: String, connect: (InetAddress, Int) -> Socket = ::dial) {
        connect(invitation.address, invitation.port).use { socket ->
            write(socket, invitation.key, SETTINGS, text)
            read(socket, invitation.key, RECEIVED)
        }
    }

    private fun dial(address: InetAddress, port: Int) =
        Socket().apply { connect(InetSocketAddress(address, port), QUIET_MS) }

    private fun write(socket: Socket, key: ByteArray, purpose: String, text: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        cipher.updateAAD(purpose.toByteArray())
        val sealed = cipher.doFinal(text.toByteArray())
        if (sealed.size > MAX_BYTES) throw IOException("too much to send")
        DataOutputStream(socket.getOutputStream().buffered()).run {
            writeInt(MAGIC)
            writeInt(sealed.size)
            write(cipher.iv)
            write(sealed)
            flush()
        }
    }

    private fun read(socket: Socket, key: ByteArray, purpose: String): String {
        socket.soTimeout = QUIET_MS
        val deadline = System.nanoTime() + WHOLE_MS * 1_000_000
        val input = DataInputStream(socket.getInputStream())
        if (input.readInt() != MAGIC) throw IOException("not ours")
        val size = input.readInt()
        if (size !in TAG_BITS / 8..MAX_BYTES) throw IOException("unexpected size")
        val iv = ByteArray(IV_BYTES).also { input.readFully(it) }
        // Grown as it arrives, so a stranger claiming a size does not get it set aside for them.
        val sealed = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        while (sealed.size() < size) {
            if (System.nanoTime() > deadline) throw IOException("too slow")
            val count = input.read(chunk, 0, minOf(chunk.size, size - sealed.size()))
            if (count < 0) throw IOException("cut short")
            sealed.write(chunk, 0, count)
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(purpose.toByteArray())
        return cipher.doFinal(sealed.toByteArray()).decodeToString()
    }
}
