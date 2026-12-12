package com.arshadshah.nimaz.data.audio

import com.google.common.truth.Truth.assertThat
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The one thing in the audio path that genuinely touches the network.
 *
 * It is a seam rather than an inline `URL.openConnection()` because of a real defect: download
 * jobs used to outlive their cancellation and keep writing progress for a surah the reader had
 * already navigated away from. The contract that matters is therefore **cancellability**, and it
 * is checked every chunk rather than once up front — a 128 kbps ayah on a slow connection is
 * seconds of transfer, and a cancel arriving mid-file has to stop it.
 *
 * A loopback socket rather than a mock: what is being asserted is what the transfer does with a
 * real stream, and a mocked `URL` would assert nothing about that.
 */
class HttpAyahAudioDownloaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // A real dispatcher on purpose: this is the one test of the actual socket transfer.
    private val downloader = HttpAyahAudioDownloader(kotlinx.coroutines.Dispatchers.IO)

    /**
     * Serves [body] once — after [hold] is released, when one is given — then closes. Returns the
     * URL to fetch. A latch rather than a `Thread.sleep`: the slow server waits exactly as long as
     * the test needs it to, and not a fixed three seconds more.
     */
    private fun serveOnce(
        body: ByteArray,
        hold: CountDownLatch? = null,
        /** The length the headers claim; a server that dies mid-body claims more than it sends. */
        declaredLength: Int = body.size,
    ): Pair<String, ServerSocket> {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            runCatching {
                server.accept().use { socket ->
                    // Read the whole request head. Closing with request bytes still unread makes
                    // some platforms (Windows) reset the connection, and a reset raises an
                    // IOException of its own — which once hid that a body cut short of its
                    // Content-Length otherwise ends as a clean, silent EOF (Linux, CI).
                    val request = socket.getInputStream().bufferedReader()
                    while (!request.readLine().isNullOrEmpty()) Unit
                    hold?.await(10, TimeUnit.SECONDS)
                    socket.getOutputStream().apply {
                        write(
                            ("HTTP/1.1 200 OK\r\nContent-Length: $declaredLength\r\n\r\n")
                                .toByteArray()
                        )
                        write(body)
                        flush()
                    }
                    // End the stream cleanly — a FIN, never a reset.
                    socket.shutdownOutput()
                }
            }
        }
        return "http://127.0.0.1:${server.localPort}/ayah.mp3" to server
    }

    @Test
    fun `the bytes served are the bytes written`() = runBlocking {
        val body = ByteArray(4096) { (it % 251).toByte() }
        val (url, server) = serveOnce(body)
        val destination = File(tempFolder.root, "ayah.mp3")

        downloader.download(url, destination)
        server.close()

        assertThat(destination.readBytes()).isEqualTo(body)
    }

    @Test
    fun `a file larger than one buffer is transferred whole`() = runBlocking {
        // The loop reads 8 KB at a time; an off-by-one there truncates every real ayah and the
        // player reports a corrupt file rather than a short one.
        val body = ByteArray(40_000) { (it % 97).toByte() }
        val (url, server) = serveOnce(body)
        val destination = File(tempFolder.root, "long.mp3")

        downloader.download(url, destination)
        server.close()

        assertThat(destination.length()).isEqualTo(40_000L)
    }

    @Test
    fun `a body cut short of its Content-Length is a failure, not a short file`() {
        // The connection dropping mid-ayah reads as an ordinary end of stream. Was: the loop took
        // that for the end of the file, and a cut-off verse was cached as if it were whole (#701).
        val (url, server) = serveOnce(ByteArray(1_000), declaredLength = 4_096)
        val destination = File(tempFolder.root, "short.mp3")

        val failure = runCatching { runBlocking { downloader.download(url, destination) } }.exceptionOrNull()
        server.close()

        assertThat(failure).isInstanceOf(java.io.IOException::class.java)
    }

    @Test
    fun `a connection that never answers surfaces as a failure, not a hang`() {
        // A server that accepts and says nothing is exactly a captive portal. Without the read
        // timeout the download coroutine would sit there for the length of the sitting.
        val server = ServerSocket(0)
        thread(isDaemon = true) { runCatching { server.accept() } }
        val destination = File(tempFolder.root, "never.mp3")

        val failure = runCatching {
            runBlocking { downloader.download("http://127.0.0.1:${server.localPort}/a.mp3", destination) }
        }.exceptionOrNull()
        server.close()

        assertThat(failure).isNotNull()
    }

    @Test
    fun `an unreachable host fails rather than writing a truncated file`() {
        val destination = File(tempFolder.root, "bad.mp3")

        val failure = runCatching {
            runBlocking { downloader.download("http://127.0.0.1:1/a.mp3", destination) }
        }.exceptionOrNull()

        assertThat(failure).isNotNull()
    }

    @Test
    fun `cancelling the download stops the transfer`() = runBlocking {
        // The defect this seam exists for: a transfer that ignores cancellation keeps writing
        // progress for a surah the reader has already left.
        val body = ByteArray(4096)
        val hold = CountDownLatch(1)
        val (url, server) = serveOnce(body, hold)
        val destination = File(tempFolder.root, "cancelled.mp3")

        val job = async(Dispatchers.IO) { downloader.download(url, destination) }
        job.cancel()
        val outcome = runCatching { job.await() }
        hold.countDown()
        server.close()

        assertThat(outcome.isFailure).isTrue()
    }
}
