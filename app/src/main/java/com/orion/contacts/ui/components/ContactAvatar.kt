package com.orion.contacts.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.absoluteValue

@Composable
fun ContactAvatar(
    name: String,
    initials: String,
    photoUri: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val bg = avatarColor(name)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (!photoUri.isNullOrBlank()) {
            val context = LocalContext.current
            val bitmap = remember(photoUri) {
                runCatching {
                    val uri = Uri.parse(photoUri)
                    when (uri.scheme) {
                        "file" -> uri.path?.let { BitmapFactory.decodeFile(it) }
                        "content" -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        else -> BitmapFactory.decodeFile(photoUri)
                    }
                }.getOrNull()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(CircleShape),
                )
                return@Box
            }
        }
        Text(
            text = initials.ifBlank { "?" },
            color = Color.White,
            fontSize = (size.value * 0.36f).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private val avatarPalette = listOf(
    Color(0xFF5C6BC0), Color(0xFF26A69A), Color(0xFFEF7043), Color(0xFFAB47BC),
    Color(0xFF42A5F5), Color(0xFF66BB6A), Color(0xFFEC407A), Color(0xFFFFA726),
    Color(0xFF8D6E63), Color(0xFF78909C),
)

fun avatarColor(name: String): Color {
    if (name.isBlank()) return avatarPalette[0]
    val idx = (name.hashCode().absoluteValue) % avatarPalette.size
    return avatarPalette[idx]
}
