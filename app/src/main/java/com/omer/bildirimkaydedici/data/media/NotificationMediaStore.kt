package com.omer.bildirimkaydedici.data.media

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.os.BundleCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Copies attached notification media (images, videos, animated GIFs, voice notes/audio)
 * into app-private storage via streaming SHA-256 deduplication before transient system URI grants expire.
 */
class NotificationMediaStore(private val context: Context) {

    private val mediaDir: File = File(context.filesDir, MEDIA_DIR_NAME).apply {
        if (!exists()) mkdirs()
    }

    data class SbnMediaSnapshot(
        val messageMediaByIndex: Map<Int, SavedMedia>,
        val notificationMediaPaths: List<String>
    )

    data class SavedMedia(
        val filePath: String,
        val mimeType: String
    )

    fun captureFromNotification(sbn: StatusBarNotification): SbnMediaSnapshot {
        val notification = sbn.notification ?: return SbnMediaSnapshot(emptyMap(), emptyList())
        val extras = notification.extras ?: Bundle.EMPTY

        val messageMedia = linkedMapOf<Int, SavedMedia>()
        val extraMediaPaths = linkedSetOf<String>()

        val compatMessaging = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)

        if (compatMessaging != null) {
            val combined = compatMessaging.historicMessages + compatMessaging.messages
            combined.forEachIndexed { idx, msg ->
                val uri = msg.dataUri ?: return@forEachIndexed
                val saved = saveMediaFromUri(uri, msg.dataMimeType)
                if (saved != null) {
                    messageMedia[idx] = saved
                    extraMediaPaths.add(saved.filePath)
                }
            }
        }

        extractBigPictureMedia(extras)?.let { path ->
            extraMediaPaths.add(path)
        }

        return SbnMediaSnapshot(
            messageMediaByIndex = messageMedia,
            notificationMediaPaths = extraMediaPaths.toList()
        )
    }

    private fun extractBigPictureMedia(extras: Bundle): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val icon = runCatching {
                BundleCompat.getParcelable(extras, Notification.EXTRA_PICTURE_ICON, Icon::class.java)
            }.getOrNull()
            if (icon != null) {
                val drawable = runCatching { icon.loadDrawable(context) }.getOrNull()
                if (drawable != null) {
                    saveBitmap(drawableToBitmap(drawable))?.let { return it }
                }
            }
        }

        val picture = runCatching {
            BundleCompat.getParcelable(extras, Notification.EXTRA_PICTURE, Bitmap::class.java)
        }.getOrNull()
        if (picture != null && !picture.isRecycled) {
            saveBitmap(picture)?.let { return it }
        }

        val bigLargeIcon = runCatching {
            BundleCompat.getParcelable(extras, Notification.EXTRA_LARGE_ICON_BIG, Bitmap::class.java)
        }.getOrNull()
        if (bigLargeIcon != null && !bigLargeIcon.isRecycled) {
            saveBitmap(bigLargeIcon)?.let { return it }
        }

        return null
    }

    fun saveMediaFromUri(uri: Uri, mimeHint: String? = null): SavedMedia? {
        val resolvedMime = mimeHint?.lowercase()?.trim()?.takeIf { it.isNotBlank() }
            ?: runCatching { context.contentResolver.getType(uri)?.lowercase()?.trim() }.getOrNull()

        if (resolvedMime != null && !isSupportedMime(resolvedMime) && resolvedMime != "application/octet-stream") {
            return null
        }

        val maxAllowedBytes = when {
            resolvedMime?.startsWith("video/") == true -> MAX_VIDEO_BYTES
            resolvedMime?.startsWith("audio/") == true -> MAX_AUDIO_BYTES
            else -> MAX_VIDEO_BYTES
        }

        val tempFile = File(mediaDir, ".tmp_${System.nanoTime()}")
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            val headerBytes = ByteArrayOutputStream(64)

            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxAllowedBytes) {
                            Log.w(TAG, "Notification media exceeded $maxAllowedBytes bytes; skipping uri=$uri")
                            return@use false
                        }
                        if (headerBytes.size() < 64) {
                            headerBytes.write(buffer, 0, minOf(read, 64 - headerBytes.size()))
                        }
                        digest.update(buffer, 0, read)
                        out.write(buffer, 0, read)
                    }
                    totalBytes > 0L
                }
            } ?: false

            if (!copied || !tempFile.exists() || tempFile.length() == 0L) {
                tempFile.delete()
                return null
            }

            val detectedMime = resolvedMime?.takeIf { isSupportedMime(it) }
                ?: detectMediaMimeFromHeader(headerBytes.toByteArray(), tempFile)
                ?: run {
                    tempFile.delete()
                    return null
                }

            val limitForDetected = when {
                detectedMime.startsWith("video/") -> MAX_VIDEO_BYTES
                detectedMime.startsWith("audio/") -> MAX_AUDIO_BYTES
                else -> MAX_IMAGE_BYTES
            }
            if (totalBytes > limitForDetected) {
                tempFile.delete()
                return null
            }

            val hashHex = digest.digest().joinToString("") { "%02x".format(it) }.take(28)
            val ext = extensionForMime(detectedMime)
            val target = File(mediaDir, "$hashHex.$ext")
            if (target.exists() && target.length() > 0L) {
                tempFile.delete()
            } else if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }

            SavedMedia(filePath = target.absolutePath, mimeType = detectedMime)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed capturing notification media uri=$uri", t)
            runCatching { tempFile.delete() }
            null
        }
    }

    fun saveBitmap(bitmap: Bitmap): String? {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        val usePng = bitmap.hasAlpha()
        val format = if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val ext = if (usePng) "png" else "jpg"
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(format, 92, out)) return null
        val bytes = out.toByteArray()
        if (bytes.isEmpty()) return null
        return writeDeduplicatedBytes(bytes, ext)
    }

    private fun writeDeduplicatedBytes(bytes: ByteArray, ext: String): String? {
        val hash = sha256Hex(bytes).take(28)
        val target = File(mediaDir, "$hash.$ext")
        if (target.exists() && target.length() > 0L) {
            return target.absolutePath
        }
        return runCatching {
            target.writeBytes(bytes)
            target.absolutePath
        }.onFailure {
            Log.e(TAG, "Failed writing captured media file", it)
        }.getOrNull()
    }

    fun cleanupOrphanFiles(referencedPaths: Set<String>) {
        val files = mediaDir.listFiles() ?: return
        for (file in files) {
            if (file.isFile && !file.name.startsWith(".tmp_") && file.absolutePath !in referencedPaths) {
                runCatching { file.delete() }
            }
        }
    }

    companion object {
        private const val TAG = "NotifMediaStore"
        private const val MEDIA_DIR_NAME = "captured_media"
        private const val MAX_IMAGE_BYTES = 15L * 1024 * 1024
        private const val MAX_VIDEO_BYTES = 35L * 1024 * 1024
        private const val MAX_AUDIO_BYTES = 12L * 1024 * 1024

        fun isSupportedMime(mimeType: String): Boolean {
            val m = mimeType.lowercase()
            return m.startsWith("image/") || m.startsWith("video/") || m.startsWith("audio/")
        }

        fun isVideoPath(path: String?): Boolean {
            if (path.isNullOrBlank()) return false
            val ext = path.substringAfterLast('.', "").lowercase()
            return ext in setOf("mp4", "3gp", "webm", "mkv", "mov")
        }

        fun isAudioPath(path: String?): Boolean {
            if (path.isNullOrBlank()) return false
            val ext = path.substringAfterLast('.', "").lowercase()
            return ext in setOf("ogg", "opus", "mp3", "m4a", "aac", "wav")
        }

        fun mimeForFilePath(path: String): String {
            return when (path.substringAfterLast('.', "").lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "mp4" -> "video/mp4"
                "3gp" -> "video/3gpp"
                "webm" -> "video/webm"
                "mkv" -> "video/x-matroska"
                "ogg", "opus" -> "audio/ogg"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "aac" -> "audio/aac"
                "wav" -> "audio/wav"
                else -> "image/jpeg"
            }
        }

        internal fun detectMediaMimeFromHeader(header: ByteArray, file: File? = null): String? {
            if (header.size >= 3 &&
                header[0] == 0xFF.toByte() &&
                header[1] == 0xD8.toByte() &&
                header[2] == 0xFF.toByte()
            ) return "image/jpeg"

            if (header.size >= 4 &&
                header[0] == 0x89.toByte() &&
                header[1] == 0x50.toByte() &&
                header[2] == 0x4E.toByte() &&
                header[3] == 0x47.toByte()
            ) return "image/png"

            if (header.size >= 12 &&
                header[0] == 'R'.code.toByte() &&
                header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte() &&
                header[3] == 'F'.code.toByte()
            ) {
                if (header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte()) return "image/webp"
                if (header[8] == 'W'.code.toByte() && header[9] == 'A'.code.toByte()) return "audio/wav"
            }

            if (header.size >= 6 &&
                header[0] == 'G'.code.toByte() &&
                header[1] == 'I'.code.toByte() &&
                header[2] == 'F'.code.toByte()
            ) return "image/gif"

            // MP4 / 3GP / M4A ftyp box
            if (header.size >= 12 &&
                header[4] == 'f'.code.toByte() &&
                header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() &&
                header[7] == 'p'.code.toByte()
            ) {
                val brand = String(header, 8, 4, Charsets.US_ASCII)
                return when {
                    brand.startsWith("M4A") -> "audio/mp4"
                    brand.startsWith("3gp") -> "video/3gpp"
                    else -> "video/mp4"
                }
            }

            // Ogg / Opus voice note
            if (header.size >= 4 &&
                header[0] == 'O'.code.toByte() &&
                header[1] == 'g'.code.toByte() &&
                header[2] == 'g'.code.toByte() &&
                header[3] == 'S'.code.toByte()
            ) return "audio/ogg"

            // WebM / MKV EBML header
            if (header.size >= 4 &&
                header[0] == 0x1A.toByte() &&
                header[1] == 0x45.toByte() &&
                header[2] == 0xDF.toByte() &&
                header[3] == 0xA3.toByte()
            ) return "video/webm"

            // Fallback BitmapFactory probe if file exists
            if (file != null && file.exists()) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                opts.outMimeType?.takeIf { it.startsWith("image/") }?.let { return it }
            }
            return null
        }

        internal fun extensionForMime(mimeType: String): String {
            return when (mimeType.lowercase().substringBefore(';').trim()) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                "video/mp4" -> "mp4"
                "video/3gpp" -> "3gp"
                "video/webm" -> "webm"
                "video/x-matroska" -> "mkv"
                "audio/ogg", "audio/opus" -> "ogg"
                "audio/mpeg" -> "mp3"
                "audio/mp4", "audio/x-m4a" -> "m4a"
                "audio/aac" -> "aac"
                "audio/wav", "audio/x-wav" -> "wav"
                else -> "jpg"
            }
        }

        private fun drawableToBitmap(drawable: Drawable): Bitmap {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                return drawable.bitmap
            }
            val width = drawable.intrinsicWidth.coerceIn(1, 2048)
            val height = drawable.intrinsicHeight.coerceIn(1, 2048)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            return bmp
        }

        private fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
