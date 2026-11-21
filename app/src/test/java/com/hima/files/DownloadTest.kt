package com.hima.files

import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger

class DownloadTest {
    @get:Rule val tmp = TemporaryFolder()

    private class MiniHttp {
        data class Route(
            val code: Int,
            val body: ByteArray = ByteArray(0),
            val headers: Map<String, String> = emptyMap(),
            val slow: Boolean = false,
            val lieAboutLength: Long = -1
        )
        private val routes = HashMap<String, Route>()
        private val ss = ServerSocket(0, 50, InetAddress.getByName(bindHost))

        companion object {
            /** Overridable per instance via subclassing not needed; default loopback. */
            var bindHost: String = "127.0.0.1"
        }
        @Volatile private var running = true
        val port: Int get() = ss.localPort

        private val thread = Thread {
            while (running) {
                val sock = try { ss.accept() } catch (e: Exception) { break }
                Thread { handle(sock) }.apply { isDaemon = true }.start()
            }
        }

        init { thread.isDaemon = true; thread.start() }

        fun route(path: String, r: Route) { routes[path] = r }

        @Volatile var lastCookie: String? = null
        @Volatile var lastUA: String? = null

        private fun handle(sock: java.net.Socket) {
            try {
                val reader = sock.getInputStream().bufferedReader()
                val line = reader.readLine() ?: return
                val path = line.split(" ").getOrNull(1)?.substringBefore('?') ?: return
                while (true) {
                    val l = reader.readLine()
                    if (l.isNullOrEmpty()) break
                    val i = l.indexOf(':')
                    if (i > 0) {
                        val k = l.substring(0, i).trim()
                        val v = l.substring(i + 1).trim()
                        if (k.equals("Cookie", true)) lastCookie = v
                        if (k.equals("User-Agent", true)) lastUA = v
                    }
                }
                val r = routes[path]
                val out = sock.getOutputStream()
                if (r == null) {
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                } else {
                    val sb = StringBuilder("HTTP/1.1 ${r.code} Status\r\n")
                    r.headers.forEach { (k, v) -> sb.append("$k: $v\r\n") }
                    if (r.code == 200) sb.append("Content-Length: ${if (r.lieAboutLength >= 0) r.lieAboutLength else r.body.size}\r\n")
                    sb.append("Connection: close\r\n\r\n")
                    out.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
                    if (r.code == 200) {
                        var sent = 0
                        while (sent < r.body.size) {
                            val n = if (r.slow) minOf(4096, r.body.size - sent) else r.body.size - sent
                            try { out.write(r.body, sent, n); out.flush() } catch (e: Exception) { break }
                            sent += n
                            if (r.slow) Thread.sleep(5)
                        }
                    }
                }
                out.flush()
            } catch (e: Exception) { } finally {
                try { sock.close() } catch (e: Exception) { }
            }
        }

        fun close() { running = false; try { ss.close() } catch (e: Exception) { } }
    }

    private lateinit var server: MiniHttp
    private lateinit var base: String

    @Before fun startServer() {
        server = MiniHttp()
        base = "http://127.0.0.1:${server.port}"
    }
    @After fun stopServer() = server.close()

    @Test fun successWithContentDisposition() {
        val payload = "PDF-FIXTURE-CONTENT".toByteArray()
        server.route("/get", MiniHttp.Route(200, payload, mapOf("Content-Disposition" to "attachment; filename=\"report.pdf\"")))
        val r = FileOps.download("$base/get", tmp.root)
        assertTrue(r.message, r.ok)
        assertEquals("report.pdf", r.file!!.name)
        assertArrayEquals(payload, r.file.readBytes())
    }

    @Test fun cookieSentOnlyToItsExactOrigin() {
        val payload = "X".toByteArray()
        server.route("/f", MiniHttp.Route(200, payload))
        val origin = "http://127.0.0.1:${server.port}"
        // same exact origin (scheme+host+port): cookie attached
        server.lastCookie = null
        val r1 = FileOps.download("$base/f", tmp.root, cookieForOrigin = origin to "session=abc123")
        assertTrue(r1.message, r1.ok)
        assertEquals("session=abc123", server.lastCookie)
        // different host: no attach
        server.lastCookie = null
        val r2 = FileOps.download("$base/f", tmp.root, cookieForOrigin = "http://example.com:80" to "session=abc123")
        assertTrue(r2.message, r2.ok)
        assertNull("cookie must not leak to a different host", server.lastCookie)
        // same host+port but different scheme (HTTPS→HTTP downgrade): no attach
        server.lastCookie = null
        val r3 = FileOps.download("$base/f", tmp.root, cookieForOrigin = "https://127.0.0.1:${server.port}" to "session=abc123")
        assertTrue(r3.message, r3.ok)
        assertNull("cookie must not survive a scheme downgrade", server.lastCookie)
        // same host+scheme but different port: no attach
        server.lastCookie = null
        val r4 = FileOps.download("$base/f", tmp.root, cookieForOrigin = "http://127.0.0.1:${server.port + 1}" to "session=abc123")
        assertTrue(r4.message, r4.ok)
        assertNull("cookie must not leak across ports", server.lastCookie)
    }

    @Test fun cookieDroppedOnCrossHostRedirect() {
        // second server on 127.0.0.2: a different host, still local loopback
        MiniHttp.bindHost = "127.0.0.2"
        val other = MiniHttp()
        MiniHttp.bindHost = "127.0.0.1"
        try {
            val payload = "Y".toByteArray()
            server.route("/redir", MiniHttp.Route(302, headers = mapOf("Location" to "http://127.0.0.2:${other.port}/final")))
            other.route("/final", MiniHttp.Route(200, payload))
            server.lastCookie = null
            other.lastCookie = null
            val r = FileOps.download("$base/redir", tmp.root, cookieForOrigin = "http://127.0.0.1:${server.port}" to "session=abc123")
            assertTrue(r.message, r.ok)
            assertEquals("session=abc123", server.lastCookie) // attached on its own origin
            assertNull("cookie must not follow a cross-host redirect", other.lastCookie)
        } finally {
            other.close()
        }
    }

    @Test fun customUserAgentSent() {
        val payload = "Z".toByteArray()
        server.route("/u", MiniHttp.Route(200, payload))
        server.lastUA = null
        val r = FileOps.download("$base/u", tmp.root, userAgent = "TestUA/9.9")
        assertTrue(r.message, r.ok)
        assertEquals("TestUA/9.9", server.lastUA)
    }

    @Test fun redirectChainFollowed() {
        server.route("/r1", MiniHttp.Route(302, headers = mapOf("Location" to "/final")))
        val payload = ByteArray(10000) { (it % 97).toByte() }
        server.route("/final", MiniHttp.Route(200, payload))
        val r = FileOps.download("$base/r1", tmp.root)
        assertTrue(r.message, r.ok)
        assertArrayEquals(payload, r.file!!.readBytes())
    }

    @Test fun redirectTooManyFails() {
        server.route("/loop", MiniHttp.Route(302, headers = mapOf("Location" to "/loop")))
        val r = FileOps.download("$base/loop", tmp.root)
        assertFalse(r.ok)
        assertTrue(tmp.root.list()!!.isEmpty())
    }

    @Test fun httpErrorLeavesNoFile() {
        val r = FileOps.download("$base/missing", tmp.root)
        assertFalse(r.ok)
        assertTrue(tmp.root.list()!!.isEmpty())
    }

    @Test fun cancelMidStreamCleansPartial() {
        val payload = ByteArray(4 * 1024 * 1024) { 7 }
        server.route("/big", MiniHttp.Route(200, payload, slow = true))
        val calls = AtomicInteger(0)
        val r = FileOps.download("$base/big", tmp.root) { calls.incrementAndGet() > 2 }
        assertFalse(r.ok); assertTrue(r.cancelled)
        assertEquals("leftovers: ${tmp.root.list()?.toList()}", 0, tmp.root.listFiles()!!.count { it.isFile })
    }

    @Test fun maliciousFilenameSanitized() {
        server.route("/evil", MiniHttp.Route(200, "X".toByteArray(),
            mapOf("Content-Disposition" to "attachment; filename=\"../../evil.sh\"")))
        val r = FileOps.download("$base/evil", tmp.root)
        assertTrue(r.message, r.ok)
        assertEquals("evil.sh", r.file!!.name)
        assertEquals(tmp.root, r.file.parentFile)
        assertTrue(File(tmp.root, "evil.sh").exists())
    }

    @Test fun existingDestinationNeverOverwritten() {
        val payload1 = "FIRST".toByteArray()
        val payload2 = "SECOND-CONTENT".toByteArray()
        server.route("/a", MiniHttp.Route(200, payload1, mapOf("Content-Disposition" to "attachment; filename=\"f.bin\"")))
        val r1 = FileOps.download("$base/a", tmp.root)
        assertTrue(r1.message, r1.ok)
        server.route("/b", MiniHttp.Route(200, payload2, mapOf("Content-Disposition" to "attachment; filename=\"f.bin\"")))
        val r2 = FileOps.download("$base/b", tmp.root)
        assertTrue(r2.message, r2.ok)
        assertEquals("f.bin", r1.file!!.name)
        assertEquals("f-1.bin", r2.file!!.name)
        assertArrayEquals(payload1, r1.file.readBytes())
        assertArrayEquals(payload2, r2.file.readBytes())
    }

    @Test fun prematureEofCleansUp() {
        server.route("/trunc", MiniHttp.Route(200, ByteArray(1000) { 1 }, lieAboutLength = 100000))
        val r = FileOps.download("$base/trunc", tmp.root)
        assertFalse(r.ok)
        assertEquals(0, tmp.root.listFiles()!!.count { it.isFile })
    }

    @Test fun nonHttpRejected() {
        val r = FileOps.download("ftp://x/y", tmp.root)
        assertFalse(r.ok)
        assertTrue(tmp.root.list()!!.isEmpty())
    }

    @Test fun urlFallbackNameAndQueryStripped() {
        server.route("/path/photo.jpg", MiniHttp.Route(200, "Z".toByteArray()))
        val r = FileOps.download("$base/path/photo.jpg?token=abc&x=1", tmp.root)
        assertTrue(r.message, r.ok)
        assertEquals("photo.jpg", r.file!!.name)
    }

    @Test fun createFolderBasics() {
        val (f1, e1) = FileOps.createFolder(tmp.root, "صور")
        assertNotNull(f1); assertNull(e1); assertTrue(f1!!.isDirectory)
        val (f2, e2) = FileOps.createFolder(tmp.root, "صور")
        assertNotNull("existing folder is fine for selection", f2); assertNull(e2)
        val (f3, e3) = FileOps.createFolder(tmp.root, "a/b")
        assertNull(f3); assertNotNull(e3)
        val (f4, e4) = FileOps.createFolder(tmp.root, "..")
        assertNull(f4); assertNotNull(e4)
        File(tmp.root, "plain.txt").writeText("x")
        val (f5, e5) = FileOps.createFolder(tmp.root, "plain.txt")
        assertNull(f5); assertNotNull(e5)
    }

    @Test fun moveIsAtomicNoReplace() {
        val src = File(tmp.root, "a.txt").apply { writeText("SRC") }
        val destDir = tmp.newFolder("d")
        File(destDir, "a.txt").writeText("DEST")
        val (ok, err) = FileOps.move(src, destDir)
        assertFalse(ok); assertNotNull(err)
        assertEquals("SRC", src.readText())
        assertEquals("DEST", File(destDir, "a.txt").readText())
    }
}
