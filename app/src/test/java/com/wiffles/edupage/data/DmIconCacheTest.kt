package com.wiffles.edupage.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The DM group avatars are cached on disk so a reopen of the conversation list does not
 * re-download every picture. The cache is keyed by chat id *and* the picture URL, so a group
 * that changes its image must not keep showing the old one.
 */
class DmIconCacheTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun cache() = DmIconCache(File(temp.root, "icons"))

    @Test
    fun `read returns what was written`() {
        val cache = cache()
        val bytes = byteArrayOf(1, 2, 3, 4)
        cache.write(chatId = 7, url = "https://school.example/img/a.png", bytes = bytes)

        assertArrayEquals(bytes, cache.read(7, "https://school.example/img/a.png"))
    }

    @Test
    fun `missing picture is not reported as cached`() {
        val cache = cache()
        assertFalse(cache.contains(7, "https://school.example/img/a.png"))
        assertNull(cache.read(7, "https://school.example/img/a.png"))
    }

    @Test
    fun `empty download is not cached`() {
        val cache = cache()
        cache.write(7, "https://school.example/img/a.png", ByteArray(0))

        assertFalse(cache.contains(7, "https://school.example/img/a.png"))
    }

    @Test
    fun `changed picture invalidates the old file`() {
        val cache = cache()
        val old = "https://school.example/img/old.png"
        val new = "https://school.example/img/new.png"

        cache.write(7, old, byteArrayOf(1))
        cache.write(7, new, byteArrayOf(2))

        assertArrayEquals(byteArrayOf(2), cache.read(7, new))
        assertFalse(cache.contains(7, old))
    }

    @Test
    fun `different chats do not evict each other`() {
        val cache = cache()
        val url = "https://school.example/img/a.png"
        cache.write(1, url, byteArrayOf(1))
        cache.write(123, url, byteArrayOf(2))

        assertArrayEquals(byteArrayOf(1), cache.read(1, url))
        assertArrayEquals(byteArrayOf(2), cache.read(123, url))
    }

    @Test
    fun `directory stays bounded`() {
        val cache = cache()
        repeat(260) { index ->
            cache.write(index, "https://school.example/img/$index.png", byteArrayOf(index.toByte()))
        }

        val files = File(temp.root, "icons").listFiles()?.filter { it.isFile }.orEmpty()
        assertTrue("cache grew to ${files.size} files", files.size <= 200)
    }

    @Test
    fun `cached bytes survive a new cache instance`() {
        val url = "https://school.example/img/a.png"
        cache().write(7, url, byteArrayOf(9))

        assertArrayEquals(byteArrayOf(9), cache().read(7, url))
    }

    @Test
    fun `url hash does not leak into the filename`() {
        val cache = cache()
        cache.write(7, "https://school.example/img/a.png", byteArrayOf(1))

        val name = File(temp.root, "icons").listFiles()!!.single().name
        assertEquals(true, name.startsWith("7-"))
        assertEquals(true, name.endsWith(".img"))
    }
}