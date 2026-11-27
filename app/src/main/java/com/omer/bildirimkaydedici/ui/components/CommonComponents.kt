package com.omer.bildirimkaydedici.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omer.bildirimkaydedici.domain.ContactResolver
import com.omer.bildirimkaydedici.ui.theme.CardOutline
import com.omer.bildirimkaydedici.ui.theme.EspressoText
import com.omer.bildirimkaydedici.ui.theme.KahvePrimary
import com.omer.bildirimkaydedici.ui.theme.KremaSurface
import com.omer.bildirimkaydedici.ui.theme.KurabiyeContainer
import com.omer.bildirimkaydedici.ui.theme.LatteSurfaceVariant
import com.omer.bildirimkaydedici.ui.theme.MutedText
import com.omer.bildirimkaydedici.ui.theme.NunitoFontFamily
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryContainerBrown
import com.omer.bildirimkaydedici.ui.theme.OnPrimaryCream
import com.omer.bildirimkaydedici.ui.theme.SecondaryText
import com.omer.bildirimkaydedici.ui.theme.SectionHeaderColor
import com.omer.bildirimkaydedici.ui.theme.SwitchOffBorder
import com.omer.bildirimkaydedici.ui.theme.SwitchOffThumb
import com.omer.bildirimkaydedici.ui.theme.SwitchOffTrack
import com.omer.bildirimkaydedici.ui.theme.avatarPaletteForId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun AppPackageIcon(
    packageName: String,
    fallbackLabel: String,
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp
) {
    val context = LocalContext.current
    val bitmapState = produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                drawableToBitmap(drawable).asImageBitmap()
            }.getOrNull()
        }
    }

    val bmp = bitmapState.value
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = fallbackLabel,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(brandColorForPackage(packageName)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackLabel.trim().take(1).uppercase(ContactResolver.TR_LOCALE).ifEmpty { "?" },
                color = Color.White,
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.44f).sp
            )
        }
    }
}

@Composable
fun ContactAvatarWithBadge(
    displayName: String,
    packageName: String,
    appName: String,
    colorSeed: Long,
    isGroup: Boolean = false,
    avatarSize: Dp = 44.dp,
    badgeSize: Dp = 20.dp
) {
    val palette = avatarPaletteForId(colorSeed)
    val initials = computeAvatarInitials(displayName, isGroup)

    Box(modifier = Modifier.size(avatarSize)) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(palette.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = palette.content,
                fontFamily = NunitoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (initials.length > 1) (avatarSize.value * 0.34f).sp else (avatarSize.value * 0.39f).sp,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 3.dp, y = 3.dp)
                .size(badgeSize)
                .clip(RoundedCornerShape(6.dp))
                .background(KremaSurface)
                .border(2.dp, KremaSurface, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            AppPackageIcon(
                packageName = packageName,
                fallbackLabel = appName,
                size = badgeSize - 3.dp,
                cornerRadius = 5.dp
            )
        }
    }
}

private fun computeAvatarInitials(name: String, isGroup: Boolean): String {
    val clean = name.trim()
    if (clean.isEmpty()) return "?"
    if (isGroup && clean.length == 2) {
        return clean.uppercase(ContactResolver.TR_LOCALE)
    }
    val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
    return if (isGroup && words.size >= 2) {
        "${words[0].first()}${words[1].first()}".uppercase(ContactResolver.TR_LOCALE)
    } else {
        clean.first().toString().uppercase(ContactResolver.TR_LOCALE)
    }
}

fun brandColorForPackage(packageName: String): Color {
    return when {
        packageName.startsWith("com.whatsapp") -> Color(0xFF22A35A)
        packageName.contains("discord") -> Color(0xFF5865F2)
        packageName.contains("telegram") -> Color(0xFF229ED9)
        packageName.contains("instagram") -> Color(0xFFD62976)
        packageName.contains("duolingo") -> Color(0xFF58A700)
        packageName.contains("signal") || packageName.contains("securesms") -> Color(0xFF3A76F0)
        packageName.contains("orca") || packageName.contains("messenger") -> Color(0xFF0084FF)
        else -> KahvePrimary
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val w = drawable.intrinsicWidth.coerceAtLeast(64).coerceAtMost(128)
    val h = drawable.intrinsicHeight.coerceAtLeast(64).coerceAtMost(128)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}

@Composable
fun LatteSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = LatteSurfaceVariant,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MutedText,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = MutedText,
                        fontFamily = NunitoFontFamily,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = NunitoFontFamily,
                        fontSize = 15.sp,
                        color = EspressoText
                    ),
                    cursorBrush = SolidColor(KahvePrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Temizle",
                        tint = MutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SutluSectionHeader(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = SectionHeaderColor,
        modifier = modifier.padding(horizontal = 8.dp)
    )
}

@Composable
fun <T> SutluSegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    segmentHeight: Dp = 40.dp,
    outerCorner: Dp = 22.dp,
    innerCorner: Dp = 18.dp
) {
    Surface(
        color = LatteSurfaceVariant,
        shape = RoundedCornerShape(outerCorner),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { item ->
                val selected = item == selectedItem
                val itemModifier = Modifier
                    .weight(1f)
                    .height(segmentHeight)
                    .then(
                        if (selected) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = RoundedCornerShape(innerCorner),
                                ambientColor = OnPrimaryContainerBrown.copy(alpha = 0.18f),
                                spotColor = OnPrimaryContainerBrown.copy(alpha = 0.18f)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(innerCorner))
                    .background(if (selected) KremaSurface else Color.Transparent)
                    .clickable { onSelect(item) }

                Box(
                    modifier = itemModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelProvider(item),
                        color = if (selected) OnPrimaryContainerBrown else SecondaryText,
                        fontFamily = NunitoFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SutluSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(52.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) KahvePrimary else SwitchOffTrack)
            .then(
                if (!checked) {
                    Modifier.border(2.dp, SwitchOffBorder, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable { onCheckedChange(!checked) },
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = if (checked) 4.dp else 6.dp)
                .size(if (checked) 24.dp else 16.dp)
                .clip(CircleShape)
                .background(if (checked) OnPrimaryCream else SwitchOffThumb)
        )
    }
}

@Composable
fun SutluBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = contentColor,
            fontFamily = NunitoFontFamily,
            fontSize = 12.sp,
            fontWeight = fontWeight,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = KurabiyeContainer.copy(alpha = 0.65f),
            shape = CircleShape,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = KahvePrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = EspressoText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MutedText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    confirmColor: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KremaSurface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = EspressoText
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) {
                Text(
                    text = confirmText,
                    color = confirmColor,
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "İptal",
                    color = MutedText,
                    fontFamily = NunitoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

fun formatTimeHHmm(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("HH:mm", ContactResolver.TR_LOCALE)
    return fmt.format(Date(millis))
}

fun formatDayChip(millis: Long): String {
    if (millis <= 0L) return ""
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

    return when {
        isSameDay(cal, today) -> "Bugün"
        isSameDay(cal, yesterday) -> "Dün"
        else -> SimpleDateFormat("d MMM", ContactResolver.TR_LOCALE).format(Date(millis))
    }
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return ""
    val day = formatDayChip(millis)
    val time = formatTimeHHmm(millis)
    return "$day $time"
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean {
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

private val LEADING_MEDIA_EMOJI_REGEX = Regex("""^[\uD83D\uDCF7\uD83C\uDFA5\uD83C\uDFA4\uD83C\uDFB5\uD83D\uDCF9\uD83D\uDD0A\uD83D\uDCE4\uD83D\uDDBC\uFE0F\s]+""")

fun cleanDisplayMessageText(rawBody: String): String {
    val trimmed = rawBody.trim()
    return when (trimmed) {
        "[Fotoğraf]" -> "Fotoğraf"
        "[Video]" -> "Video"
        "[Sesli Mesaj]" -> "Sesli mesaj"
        else -> {
            val noEmoji = trimmed.replace(LEADING_MEDIA_EMOJI_REGEX, "").trim()
            if (noEmoji.isEmpty()) trimmed else noEmoji
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Panoya kopyalandı", Toast.LENGTH_SHORT).show()
}
