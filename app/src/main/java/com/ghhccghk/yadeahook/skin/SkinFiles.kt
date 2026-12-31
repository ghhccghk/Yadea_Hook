package com.ghhccghk.yadeahook.skin

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.ghhccghk.yadeahook.settings.SkinSettings
import com.ghhccghk.yadeahook.settings.SkinSlot
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest

internal enum class SkinFormat(vararg val extensions: String) {
    Gif("gif"), Webp("webp"), Png("png"), Jpeg("jpg", "jpeg");

    companion object {
        fun detect(bytes: ByteArray): SkinFormat? {
            fun ascii(offset: Int, magic: String): Boolean = bytes.size >= offset + magic.length &&
                magic.indices.all { bytes[offset + it].toInt() == magic[it].code }
            fun prefix(vararg magic: Int): Boolean = bytes.size >= magic.size &&
                magic.indices.all { (bytes[it].toInt() and 255) == magic[it] }
            return when {
                ascii(0, "GIF87a") || ascii(0, "GIF89a") -> Gif
                ascii(0, "RIFF") && ascii(8, "WEBP") -> Webp
                prefix(137, 80, 78, 71, 13, 10, 26, 10) -> Png
                prefix(255, 216, 255) -> Jpeg
                else -> null
            }
        }
    }
}

internal object SkinFiles {
    const val MAX_BYTES = 20L * 1024 * 1024
    const val MAX_EDGE = 2160
    fun uri(token: String) = "xposed://com.ghhccghk.yadeahook/skins/" + token

    fun remoteName(token: String): String {
        require(token.isNotEmpty() && SkinSettings.normalizeToken(token) == token)
        return "skin-" + token
    }

    fun local(context: Context, token: String): File {
        require(token.isNotEmpty() && SkinSettings.normalizeToken(token) == token)
        return File(File(context.filesDir, "skins"), token + ".skin")
    }

    fun copyAndHash(input: InputStream, output: File, limit: Long = MAX_BYTES): String {
        val hash = MessageDigest.getInstance("SHA-256")
        output.outputStream().buffered().use { sink ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= limit) { "图片超过 20 MB" }
                sink.write(buffer, 0, count)
                hash.update(buffer, 0, count)
            }
        }
        return hash.digest().toHexString()
    }

    fun supportsDimensions(width: Int, height: Int): Boolean = width in 1..MAX_EDGE && height in 1..MAX_EDGE

    fun decode(file: File, targetEdge: Int = MAX_EDGE): Drawable {
        return ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val (width, height) = info.size.run { width to height }
            require(supportsDimensions(width, height)) { "图片长边不能超过 2160 px" }
            decoder.setOnPartialImageListener { false }
            val edge = maxOf(width, height)
            if (edge > targetEdge) {
                decoder.setTargetSize(
                    (width * targetEdge / edge).coerceAtLeast(1),
                    (height * targetEdge / edge).coerceAtLeast(1),
                )
            }
        }.also { if (it is AnimatedImageDrawable) it.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE }
    }

    fun importImage(context: Context, source: Uri): SkinSlot {
        val directory = File(context.filesDir, "skins").apply { mkdirs() }
        val temporary = File.createTempFile("import-", ".tmp", directory)
        try {
            val token = context.contentResolver.openInputStream(source)?.use { copyAndHash(it, temporary) }
                ?: error("无法读取所选文件")
            val format = format(temporary) ?: error("仅支持 GIF、WebP、PNG 和 JPEG 图片")
            val name = context.contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
            val extension = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
            require(extension.isEmpty() || extension in format.extensions) { "文件扩展名与图片格式不一致" }
            decode(temporary)
            publish(temporary, local(context, token))
            return SkinSlot(token, uri(token))
        } finally {
            temporary.delete()
        }
    }

    private fun format(file: File): SkinFormat? = file.inputStream().use { input ->
        val bytes = ByteArray(12)
        val count = input.read(bytes)
        SkinFormat.detect(bytes.copyOf(count.coerceAtLeast(0)))
    }

    fun publish(temporary: File, destination: File) {
        Files.move(temporary.toPath(), destination.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    fun cache(context: Context) = File(context.filesDir, "yadeahook-skin-cache")

    fun readIntoCache(slot: SkinSlot, cached: File, open: (String) -> InputStream): File {
        require(uri(slot.token) == slot.uri) { "Invalid skin URI" }
        cached.parentFile?.mkdirs()
        val temporary = File.createTempFile("copy-", ".tmp", cached.parentFile)
        try {
            val token = open(remoteName(slot.token)).use { copyAndHash(it, temporary) }
            require(token == slot.token) { "Skin checksum mismatch" }
            require(format(temporary) != null) { "Invalid image format" }
            publish(temporary, cached)
            return cached
        } finally {
            temporary.delete()
        }
    }

    fun matchesCache(file: File, token: String): Boolean {
        if (!file.isFile || file.length() !in 1..MAX_BYTES) return false
        return file.inputStream().use { matchesHash(it, token) }
    }

    fun matchesRemote(fd: ParcelFileDescriptor, token: String): Boolean =
        ParcelFileDescriptor.AutoCloseInputStream(fd).use { matchesHash(it, token) }

    private fun matchesHash(input: InputStream, token: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val size = input.read(buffer)
            if (size < 0) break
            total += size
            if (total > MAX_BYTES) return false
            digest.update(buffer, 0, size)
        }
        return digest.digest().toHexString() == token
    }
}
