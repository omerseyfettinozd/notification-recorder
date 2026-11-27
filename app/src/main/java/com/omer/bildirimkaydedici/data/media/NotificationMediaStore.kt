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
import java.io.InputStream
import java.security.MessageDigest

/**
 * Copies attached notification images (MessagingStyle dataUri and BigPicture bitmaps/icons)
 * into app-private storage before transient system URI grants expire.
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
                val saved = saveImageFromUri(uri, msg.dataMimeType)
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

    fun saveImageFromUri(uri: Uri, mimeHint: String? = null): SavedMedia? {
        val resolvedMime = mimeHint?.lowercase()?.takeIf { it.isNotBlank() }
            ?: runCatching { context.contentResolver.getType(uri)?.lowercase() }.getOrNull()

        if (resolvedMime != null && !resolvedMime.startsWith("image/") && resolvedMime != "application/octet-stream") {
            return null
        }

        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { readBoundedBytes(it, MAX_MEDIA_BYTES) }
        }.onFailure {
            Log.w(TAG, "Failed reading notification media uri=$uri", it)
        }.getOrNull() ?: return null

        if (bytes.isEmpty()) return null

        val detectedMime = detectImageMimeType(bytes) ?: resolvedMime?.takeIf { it.startsWith("image/") } ?: return null
        val path = writeDeduplicated(bytes, extensionForMime(detectedMime)) ?: return null
        return SavedMedia(filePath = path, mimeType = detectedMime)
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
        return writeDeduplicated(bytes, ext)
    }

    private fun writeDeduplicated(bytes: ByteArray, ext: String): String? {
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
            if (file.isFile && file.absolutePath !in referencedPaths) {
                runCatching { file.delete() }
            }
        }
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray? {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                Log.w(TAG, "Notification media exceeded $maxBytes bytes limit; skipping")
                return null
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        private const val TAG = "NotifMediaStore"
        private const val MEDIA_DIR_NAME = "captured_media"
        private const val MAX_MEDIA_BYTES = 12 * 1024 * 1024

        internal fun detectImageMimeType(bytes: ByteArray): String? {
            if (bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
            ) {
                return "image/jpeg"
            }
            if (bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() &&
                bytes[3] == 0x47.toByte()
            ) {
                return "image/png"
            }
            if (bytes.size >= 12 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()
            ) {
                return "image/webp"
            }
            if (bytes.size >= 6 &&
                bytes[0] == 'G'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte()
            ) {
                return "image/gif"
            }
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            return opts.outMimeType?.takeIf { it.startsWith("image/") }
        }

        internal fun extensionForMime(mimeType: String): String {
            return when (mimeType.lowercase()) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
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
