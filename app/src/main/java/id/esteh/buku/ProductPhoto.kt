package id.esteh.buku

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream

private const val PHOTO_SIDE = 480
const val MAX_PHOTO_LENGTH = 320_000

// Only the bounded thumbnail enters Room and backups. No path or gallery permission is retained.
fun importPhoto(resolver: ContentResolver, uri: Uri): String {
    fun stream() = requireNotNull(resolver.openInputStream(uri))
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
    stream().use { BitmapFactory.decodeStream(it, null, options) }
    val side = maxOf(options.outWidth, options.outHeight)
    require(side > 0)
    options.inJustDecodeBounds = false
    while (side / options.inSampleSize > PHOTO_SIDE * 2) options.inSampleSize *= 2
    val rotation = runCatching {
        stream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
    }.getOrDefault(1)
    val source = requireNotNull(stream().use { BitmapFactory.decodeStream(it, null, options) })
    val scale = (PHOTO_SIDE.toFloat() / maxOf(source.width, source.height)).coerceAtMost(1f)
    val matrix = Matrix().apply {
        setScale(if (rotation in listOf(2, 4, 5, 7)) -scale else scale, scale)
        postRotate(when (rotation) {
            3, 4 -> 180f
            6, 7 -> 90f
            5, 8 -> -90f
            else -> 0f
        })
    }
    val small = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    val data = ByteArrayOutputStream()
    check(small.compress(Bitmap.CompressFormat.JPEG, 83, data))
    return Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP).also { checkPhoto(it) }
}

private fun decodePhoto(photo: String): Bitmap {
    require(photo.length in 1..MAX_PHOTO_LENGTH)
    val bytes = Base64.decode(photo, Base64.NO_WRAP)
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
    require(size.outMimeType == "image/jpeg" && size.outWidth in 1..PHOTO_SIDE && size.outHeight in 1..PHOTO_SIDE)
    return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
}

fun checkPhoto(photo: String) {
    try {
        decodePhoto(photo).recycle()
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("Foto produk tidak valid", e)
    }
}

@Composable
fun ProductPicture(photo: String, style: Int, modifier: Modifier) {
    if (photo.isEmpty()) {
        DrinkArt(style, modifier)
        return
    }
    key(photo) {
        val image by produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.Default) {
                runCatching { decodePhoto(photo).asImageBitmap() }.getOrNull()
            }
        }
        val bitmap = image
        if (bitmap != null) Image(bitmap, null, modifier, contentScale = ContentScale.Crop)
        else DrinkArt(style, modifier)
    }
}

@Composable
fun PhotoPicker(photo: String, style: Int, busy: Boolean, loading: (Boolean) -> Unit, change: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var error by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(GetContent()) { uri ->
        if (uri != null) scope.launch {
            loading(true)
            error = false
            try {
                change(withContext(Dispatchers.IO) { importPhoto(resolver, uri) })
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (failure: Exception) {
                error = true
            } finally {
                loading(false)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ProductPicture(photo, style, Modifier.size(76.dp).clip(RoundedCornerShape(17.dp)))
        Column {
            OutlinedButton({ pick.launch("image/*") }, enabled = !busy) {
                Text(if (busy) "Memuat…" else if (photo.isBlank()) "Pilih foto" else "Ganti foto")
            }
            if (photo.isNotEmpty()) TextButton({ change(""); error = false }, enabled = !busy) {
                Text("Hapus foto", color = colors.error)
            }
        }
    }
    if (error) Text("Foto tidak bisa dibaca. Coba gambar lain.", color = colors.error)
}
