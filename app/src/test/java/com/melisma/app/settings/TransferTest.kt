package com.melisma.app.settings

import com.melisma.app.settings.Transfer.Invitation
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** Both ends over a real socket, on this machine alone. */
class TransferTest {

    private val receiver = Transfer.Receiver(InetAddress.getLoopbackAddress())
    private val invitation = receiver.invitation

    @After
    fun tearDown() = receiver.close()

    private fun receiving(apply: (String) -> Boolean = { true }) =
        CompletableFuture.supplyAsync { receiver.receive(apply = apply) }

    private fun CompletableFuture<String?>.result() = get(20, TimeUnit.SECONDS)

    private fun with(key: ByteArray) = Invitation(invitation.address, invitation.port, key)

    @Test
    fun `what is sent is what arrives`() {
        val received = receiving()
        val text = "{\"words\":\"宇宙\"}" + "x".repeat(200_000)

        Transfer.send(invitation, text)

        assertEquals(text, received.result())
    }

    @Test
    fun `a sender without the key is ignored and the real one still gets through`() {
        val received = receiving()

        assertThrows(IOException::class.java) { Transfer.send(with(ByteArray(32)), "not yours") }
        Transfer.send(invitation, "yours")

        assertEquals("yours", received.result())
    }

    @Test
    fun `noise and a claim to be enormous are dropped`() {
        val received = receiving()

        Socket(invitation.address, invitation.port).use { it.getOutputStream().write("GET / HTTP/1.1\r\n\r\n".toByteArray()) }
        Socket(invitation.address, invitation.port).use { socket ->
            DataOutputStream(socket.getOutputStream()).run {
                writeInt(0x4D4C5331)
                writeInt(Int.MAX_VALUE)
            }
            assertEquals(-1, socket.getInputStream().read())
        }
        Transfer.send(invitation, "after")

        assertEquals("after", received.result())
    }

    @Test
    fun `the phone is not told it worked when the television could not use it`() {
        val received = receiving { it == "a backup" }

        assertThrows(IOException::class.java) { Transfer.send(invitation, "something else") }
        Transfer.send(invitation, "a backup")

        assertEquals("a backup", received.result())
    }

    @Test
    fun `the phone hears it worked only once the settings are in place`() {
        val inPlace = java.util.concurrent.CountDownLatch(1)
        val received = receiving { inPlace.await(20, TimeUnit.SECONDS) }
        val sending = CompletableFuture.runAsync { Transfer.send(invitation, "a backup") }

        assertThrows(java.util.concurrent.TimeoutException::class.java) { sending.get(500, TimeUnit.MILLISECONDS) }
        inPlace.countDown()

        sending.get(20, TimeUnit.SECONDS)
        assertEquals("a backup", received.result())
    }

    @Test
    fun `what was called off while it was arriving is not applied`() {
        // Still waiting when the phone connects, and gone by the time all of it is here.
        val asked = java.util.concurrent.atomic.AtomicInteger()
        var applied = false
        val received = CompletableFuture.supplyAsync {
            receiver.receive(wanted = { asked.incrementAndGet() == 1 }) { applied = true; true }
        }

        assertThrows(IOException::class.java) { Transfer.send(invitation, "a backup") }

        assertNull(received.result())
        assertFalse(applied)
    }

    @Test
    fun `nothing travels in the clear`() {
        java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { tap ->
            val seen = CompletableFuture.supplyAsync {
                tap.accept().use { socket ->
                    socket.soTimeout = 1_000
                    val bytes = java.io.ByteArrayOutputStream()
                    runCatching { while (true) bytes.write(socket.getInputStream().read().also { check(it >= 0) }) }
                    bytes.toByteArray().toString(Charsets.ISO_8859_1)
                }
            }
            runCatching { Transfer.send(Invitation(tap.inetAddress, tap.localPort, invitation.key), "obviously-fake-token") }

            val wire = seen.get(20, TimeUnit.SECONDS)
            assertTrue(wire.length > 20)
            assertFalse("obviously-fake-token" in wire)
        }
    }

    @Test
    fun `closing it stops the waiting, and it stops when no longer wanted`() {
        val received = receiving()
        receiver.close()
        assertNull(received.result())

        Transfer.Receiver(InetAddress.getLoopbackAddress()).use { assertNull(it.receive(wanted = { false }) { true }) }
    }

    @Test
    fun `every code has a key of its own`() {
        Transfer.Receiver(InetAddress.getLoopbackAddress()).use {
            assertNotEquals(invitation.key.toList(), it.invitation.key.toList())
        }
    }

    @Test
    fun `a code survives being written out and read`() {
        val home = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 4, 20))
        val read = requireNotNull(Invitation.decode(Invitation(home, 41_234, invitation.key).encode()))

        assertEquals(home, read.address)
        assertEquals(41_234, read.port)
        assertArrayEquals(invitation.key, read.key)
    }

    @Test
    fun `a code for anywhere but a home network is refused`() {
        val key = "A".repeat(43)
        assertTrue(Invitation.decode("melisma-tv1:192.168.1.9:5000:$key") != null)

        assertNull(Invitation.decode("melisma-tv1:8.8.8.8:5000:$key"))
        assertNull(Invitation.decode("melisma-tv1:example.com:5000:$key"))
        assertNull(Invitation.decode("melisma-tv1:192.168.1.9.example.com:5000:$key"))
        assertNull(Invitation.decode("melisma-tv1:192.168.1.999:5000:$key"))
        assertNull(Invitation.decode("melisma-tv1:192.168.1.9:0:$key"))
        assertNull(Invitation.decode("melisma-tv1:192.168.1.9:5000:AAAA"))
        assertNull(Invitation.decode("https://example.com"))
    }
}
