package com.ghhccghk.yadeahook.skin

import com.ghhccghk.yadeahook.settings.SkinSettings
import com.ghhccghk.yadeahook.settings.SkinSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SkinFilesTest {
    @get:Rule val directory = TemporaryFolder()

    @Test
    fun detectsSupportedFileHeaders() {
        assertEquals(SkinFormat.Gif, SkinFormat.detect("GIF87a".encodeToByteArray()))
        assertEquals(SkinFormat.Gif, SkinFormat.detect("GIF89a".encodeToByteArray()))
        assertEquals(SkinFormat.Webp, SkinFormat.detect("RIFF0000WEBP".encodeToByteArray()))
        assertEquals(SkinFormat.Png, SkinFormat.detect(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)))
        assertEquals(SkinFormat.Jpeg, SkinFormat.detect(byteArrayOf(-1, -40, -1)))
        assertNull(SkinFormat.detect("picture.gif".encodeToByteArray()))
        assertNull(SkinFormat.detect("RIFF0000W".encodeToByteArray()))
    }

    @Test
    fun validatesDimensionsAndBoundsCopies() {
        assertTrue(SkinFiles.supportsDimensions(2160, 2160))
        assertFalse(SkinFiles.supportsDimensions(2161, 1))
        assertFalse(SkinFiles.supportsDimensions(0, 50))
        val file = directory.newFile()
        val data = "abc".encodeToByteArray()
        val token = SkinFiles.copyAndHash(data.inputStream(), file, limit = 3)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", token)
        assertTrue(SkinFiles.matchesCache(file, token))
        assertThrows(IllegalArgumentException::class.java) {
            SkinFiles.copyAndHash(data.inputStream(), file, limit = 2)
        }
    }

    @Test
    fun rejectsCorruptTransferWithoutReplacingExistingCache() {
        val cache = directory.newFile("cover.skin").apply { writeText("original") }
        val data = "GIF89a-test".encodeToByteArray()
        val hashFile = directory.newFile("hash-source")
        val token = SkinFiles.copyAndHash(data.inputStream(), hashFile)
        val slot = SkinSlot(token, SkinFiles.uri(token))
        assertThrows(IllegalArgumentException::class.java) {
            SkinFiles.readIntoCache(slot, cache) { "bad data".byteInputStream() }
        }
        assertEquals("original", cache.readText())
        assertEquals(cache, SkinFiles.readIntoCache(slot, cache) {
            assertEquals("skin-" + token, it)
            data.inputStream()
        })
        assertTrue(SkinFiles.matchesCache(cache, token))
        assertEquals(emptyList<File>(), directory.root.listFiles().orEmpty().filter { it.extension == "tmp" })
    }

    @Test
    fun usesMatchingSlotsAndFallsBackToTheOtherSlot() {
        val light = "a".repeat(64)
        val dark = "b".repeat(64)
        val settings = SkinSettings(
            enabled = true,
            lightToken = light,
            lightUri = SkinFiles.uri(light),
            darkToken = dark,
            darkUri = SkinFiles.uri(dark),
        )
        assertNull(settings.copy(enabled = false).selectedSlot(false))
        assertNull(SkinSettings(enabled = true).selectedSlot(true))
        assertEquals(light, settings.selectedSlot(false)?.token)
        assertEquals(dark, settings.selectedSlot(true)?.token)
        assertEquals(light, settings.copy(darkUri = SkinFiles.uri(light)).selectedSlot(true)?.token)
        assertEquals(dark, settings.copy(lightToken = "bad").selectedSlot(false)?.token)
    }
}
