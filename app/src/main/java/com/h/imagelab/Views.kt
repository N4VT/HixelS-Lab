package com.h.imagelab
import android.content.*
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore.Files
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

@Composable fun Compare(a: Bitmap, b: Bitmap) {
    var pos by remember { mutableFloatStateOf(0.5f) }
    var vertical by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val before = remember(a) { a.asImageBitmap() }; val after = remember(b) { b.asImageBitmap() }
    Chips(listOf("Kiri-kanan", "Atas-bawah"), if (vertical) "Atas-bawah" else "Kiri-kanan") { vertical = it == "Atas-bawah" }
    Canvas(Modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height).pointerInput(vertical) {
        detectDragGestures { ch, _ -> ch.consume(); pos = (if (vertical) ch.position.y / size.height else ch.position.x / size.width).coerceIn(0f, 1f) }
    }) {
        val dst = IntSize((size.width * zoom).toInt(), (size.height * zoom).toInt())
        val off = IntOffset(((size.width - dst.width) / 2).toInt(), ((size.height - dst.height) / 2).toInt())
        clipRect {
            drawImage(after, dstOffset = off, dstSize = dst)
            clipRect(right = if (vertical) size.width else size.width * pos, bottom = if (vertical) size.height * pos else size.height) {
                drawImage(before, dstOffset = off, dstSize = dst)
            }
            val s = if (vertical) androidx.compose.ui.geometry.Offset(0f, size.height * pos) else androidx.compose.ui.geometry.Offset(size.width * pos, 0f)
            val e = if (vertical) androidx.compose.ui.geometry.Offset(size.width, s.y) else androidx.compose.ui.geometry.Offset(s.x, size.height)
            drawLine(Color.White, s, e, 6f)
        }
    }
    Text("Sebelum ${if (vertical) "di atas" else "di kiri"}, sesudah ${if (vertical) "di bawah" else "di kanan"}. Zoom ${"%.1f".format(zoom)}x")
    Slider(zoom, { zoom = it }, valueRange = 1f..6f)
}

data class Media(val uri: Uri, val video: Boolean)
private val cache = object : LruCache<Uri, Bitmap>(48 * 1024 * 1024) { override fun sizeOf(key: Uri, value: Bitmap) = value.byteCount }

@Composable fun Gallery(cols: Int, open: (Uri) -> Unit) {
    val c = LocalContext.current
    var items by remember { mutableStateOf<List<Media>>(emptyList()) }
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(RequestMultiplePermissions()) { asked++ }
    LaunchedEffect(Unit) {
        ask.launch(if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.POST_NOTIFICATIONS")
        else arrayOf("android.permission.READ_EXTERNAL_STORAGE"))
    }
    LaunchedEffect(asked) {
        items = withContext(Dispatchers.IO) {
            val list = mutableListOf<Media>(); val base = Files.getContentUri("external")
            c.contentResolver.query(base, arrayOf("_id", "media_type"), "media_type IN (1,3)", null, "date_added DESC")?.use {
                while (it.moveToNext()) {
                    val v = it.getInt(1) == 3
                    val root = if (v) android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI else android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    list += Media(ContentUris.withAppendedId(root, it.getLong(0)), v)
                }
            }
            list
        }
    }
    if (items.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Button({ ask.launch(arrayOf("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO")) }) { Text("Izinkan akses foto dan video") } }
    LazyVerticalGrid(GridCells.Fixed(cols), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(items, key = { it.uri.toString() }) { m ->
            val thumb by produceState(cache.get(m.uri), m.uri) {
                if (value == null) value = withContext(Dispatchers.IO) { runCatching { c.contentResolver.loadThumbnail(m.uri, Size(256, 256), null) }.getOrNull()?.also { cache.put(m.uri, it) } }
            }
            Box(Modifier.aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceVariant).clickable {
                if (m.video) runCatching { c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(m.uri, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                else open(m.uri)
            }, Alignment.Center) {
                thumb?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                if (m.video) Icon(Icons.Default.PlayCircle, "Video", tint = Color.White)
            }
        }
    }
}
