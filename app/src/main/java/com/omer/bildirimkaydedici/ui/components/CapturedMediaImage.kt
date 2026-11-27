package com.omer.bildirimkaydedici.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.omer.bildirimkaydedici.data.media.NotificationMediaStore
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.ChipBorder
import com.omer.bildirimkaydedici.ui.theme.EspressoText
import com.omer.bildirimkaydedici.ui.theme.KahvePrimary
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.LatteSurfaceVariant
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryContainerBrown
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryCream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val MediaPlaceholderBg = Color(0xFFD9C2A3)
private val MediaOverflowBg = Color(0xFF8C6243)

@Composable
fun TimelineMediaGrid(
    paths: List<String>,
    onMediaClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visualPaths = paths.filterNot { NotificationMediaStore.isAudioPath(it) }
    if (visualPaths.isEmpty()) return

    val displayed = visualPaths.take(4)
    val overflow = (visualPaths.size - 3).coerceAtLeast(0)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        displayed.forEachIndexed { idx, path ->
            val showOverflow = idx == 3 && visualPaths.size > 4
            val isVideo = NotificationMediaStore.isVideoPath(path)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MediaPlaceholderBg)
                    .clickable { onMediaClick(path) },
                contentAlignment = Alignment.Center
            ) {
                CapturedImagePreview(
                    path = path,
                    isVideo = isVideo,
                    maxDecodePx = 360,
                    modifier = Modifier.fillMaxSize()
                )
                if (showOverflow) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MediaOverflowBg.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+$overflow",
                            color = OnPrimaryCream,
                            fontFamily = NunitoFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else if (isVideo) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(KremaSurface.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Video",
                            tint = OnPrimaryContainerBrown,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        // Keep 4-column proportion when fewer than 4 items
        repeat((4 - displayed.size).coerceAtLeast(0)) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun AudioVoiceBubbleContent(
    path: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(path) { mutableStateOf(false) }
    var player by remember(path) { mutableStateOf<MediaPlayer?>(null) }
    val durationLabel by produceState(initialValue = "0:00", path) {
        value = withContext(Dispatchers.IO) { readMediaDurationLabel(path) ?: "0:00" }
    }

    DisposableEffect(path) {
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
        }
    }

    val bars = remember { listOf(8, 16, 22, 12, 18, 10, 20, 14, 8, 16, 12, 6) }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(KahvePrimary)
                .clickable {
                    if (isPlaying) {
                        runCatching { player?.pause() }
                        isPlaying = false
                    } else {
                        val started = runCatching {
                            val mp = player ?: MediaPlayer().apply {
                                setDataSource(path)
                                prepare()
                                setOnCompletionListener { isPlaying = false }
                            }
                            player = mp
                            mp.start()
                            true
                        }.getOrElse { false }
                        if (started) {
                            isPlaying = true
                        } else {
                            openMediaExternally(context, path)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Duraklat" else "Sesli mesajı oynat",
                tint = OnPrimaryCream,
                modifier = Modifier.size(18.dp)
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .height(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            bars.forEachIndexed { idx, h ->
                val active = isPlaying || idx < 4
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(h.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) KahvePrimary else ChipBorder)
                )
            }
        }

        Text(
            text = durationLabel,
            color = MutedText,
            fontFamily = NunitoFontFamily,
            fontSize = 12.sp
        )
    }
}

@Composable
fun CapturedMediaStrip(
    paths: List<String>,
    thumbHeight: Dp = 110.dp,
    onImageClick: (String) -> Unit
) {
    if (paths.isEmpty()) return
    val context = LocalContext.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        paths.forEach { path ->
            if (NotificationMediaStore.isAudioPath(path)) {
                Surface(
                    color = KremaSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardOutline),
                    modifier = Modifier.width(230.dp)
                ) {
                    AudioVoiceBubbleContent(
                        path = path,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            } else {
                val isVideo = NotificationMediaStore.isVideoPath(path)
                val durationLabel by produceState<String?>(initialValue = null, path, isVideo) {
                    value = if (isVideo) {
                        withContext(Dispatchers.IO) { readMediaDurationLabel(path) }
                    } else {
                        null
                    }
                }
                Box(
                    modifier = Modifier
                        .height(thumbHeight)
                        .width(if (paths.size == 1) 188.dp else 132.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onImageClick(path) }
                ) {
                    CapturedImagePreview(
                        path = path,
                        isVideo = isVideo,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isVideo) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(44.dp)
                                .background(KremaSurface.copy(alpha = 0.92f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Videoyu oynat",
                                tint = OnPrimaryContainerBrown,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        if (!durationLabel.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(EspressoText.copy(alpha = 0.7f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = durationLabel!!,
                                    color = OnPrimaryCream,
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CapturedImagePreview(
    path: String,
    isVideo: Boolean = NotificationMediaStore.isVideoPath(path),
    modifier: Modifier = Modifier,
    maxDecodePx: Int = 960,
    contentScale: ContentScale = ContentScale.Crop
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, isVideo, maxDecodePx) {
        value = withContext(Dispatchers.IO) {
            if (isVideo) decodeVideoThumbnail(path) else decodeSampledBitmap(path, maxDecodePx)
        }
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = if (isVideo) "Yakalanan video" else "Yakalanan fotoğraf",
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Surface(
            color = LatteSurfaceVariant,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CardOutline),
            modifier = modifier
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.BrokenImage,
                    contentDescription = if (isVideo) "Video" else "Görsel yüklenemedi",
                    tint = MutedText,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun FullScreenMediaDialog(
    path: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isVideo = NotificationMediaStore.isVideoPath(path)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EspressoText.copy(alpha = 0.95f))
        ) {
            CapturedImagePreview(
                path = path,
                isVideo = isVideo,
                maxDecodePx = 2048,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(44.dp)
                    .background(KremaSurface.copy(alpha = 0.2f), CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Görseli Kapat", tint = OnPrimaryCream)
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isVideo) {
                    Button(
                        onClick = { openMediaExternally(context, path) },
                        colors = ButtonDefaults.buttonColors(containerColor = KahvePrimary),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = OnPrimaryCream, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Videoyu oynat", color = OnPrimaryCream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    OutlinedButton(
                        onClick = {
                            val saved = saveCapturedMediaToGallery(context, path)
                            Toast.makeText(
                                context,
                                if (saved) "Galeriye kaydedildi" else "Kaydedilemedi",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        border = BorderStroke(1.dp, OnPrimaryCream.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = OnPrimaryCream, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeriye kaydet", color = OnPrimaryCream, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

fun readMediaDurationLabel(path: String): String? {
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: return null
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        "%d:%02d".format(min, sec)
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun decodeSampledBitmap(path: String, maxSizePx: Int): ImageBitmap? {
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        while (
            bounds.outWidth / inSampleSize > maxSizePx ||
            bounds.outHeight / inSampleSize > maxSizePx
        ) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        BitmapFactory.decodeFile(path, decodeOpts)?.asImageBitmap()
    }.getOrNull()
}

private fun decodeVideoThumbnail(path: String): ImageBitmap? {
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(path)
        retriever.getFrameAtTime(0)?.asImageBitmap()
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

fun openMediaExternally(context: Context, path: String) {
    val file = File(path)
    if (!file.exists()) {
        Toast.makeText(context, "Medya dosyası bulunamadı", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, NotificationMediaStore.mimeForFilePath(path))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Medyayı Aç"))
    }.onFailure {
        Toast.makeText(context, "Bu medyayı açacak uygulama bulunamadı", Toast.LENGTH_SHORT).show()
    }
}

private fun saveCapturedMediaToGallery(context: Context, path: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val file = File(path)
    if (!file.exists()) return false

    val isVideo = NotificationMediaStore.isVideoPath(path)
    val mime = NotificationMediaStore.mimeForFilePath(path)
    val ext = file.extension.ifBlank { if (isVideo) "mp4" else "jpg" }
    val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val relativeDir = if (isVideo) "Movies/BildirimKaydedici" else "Pictures/BildirimKaydedici"

    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "BK_${System.currentTimeMillis()}.$ext")
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }

    val resolver = context.contentResolver
    val uri = resolver.insert(collection, values) ?: return false
    return runCatching {
        resolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { input -> input.copyTo(out) }
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        true
    }.getOrElse {
        runCatching { resolver.delete(uri, null, null) }
        false
    }
}
