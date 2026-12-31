package com.h.imagelab
import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

enum class Tool(val title: String, val desc: String, val icon: ImageVector) {
    GPU("Upscale GPU", "Tanpa AI, cepat", Icons.Default.Speed),
    AI("Upscale AI", "Detail 4x", Icons.Default.AutoAwesome),
    COMPRESS("Kompres", "Kecilkan file", Icons.Default.Compress),
    CONVERT("Ubah format", "PNG, JPG, WebP", Icons.Default.SwapHoriz),
    ROTATE("Putar", "90 derajat", Icons.Default.RotateRight),
    FLIP("Cermin", "Balik horizontal", Icons.Default.Flip),
    GRAY("Hitam putih", "Filter monokrom", Icons.Default.FilterBAndW)
}
val formats = listOf("PNG", "JPG", "WEBP")

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); enableEdgeToEdge()
        val pref = getSharedPreferences("set", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(pref.getBoolean("dark", false)) }
            var format by remember { mutableStateOf(pref.getString("fmt", "PNG")!!) }
            var tool by remember { mutableStateOf<Tool?>(null) }
            var tab by remember { mutableIntStateOf(0) }
            val blue = Color(0xFF0053D3)
            MaterialTheme(if (dark) darkColorScheme(primary = Color(0xFFAFC6FF)) else lightColorScheme(primary = blue, primaryContainer = Color(0xFFDCE6FF))) {
                val t = tool
                if (t != null) { BackHandler { tool = null }; Editor(t, format) { tool = null } }
                else Scaffold(bottomBar = {
                    NavigationBar {
                        listOf("Beranda" to Icons.Default.Home, "Pengaturan" to Icons.Default.Settings).forEachIndexed { i, (n, ic) ->
                            NavigationBarItem(tab == i, { tab = i }, { Icon(ic, null) }, label = { Text(n) })
                        }
                    }
                }) { pad ->
                    if (tab == 0) LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(pad), contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item(span = { GridItemSpan(2) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(painterResource(R.drawable.logo), null, Modifier.size(52.dp))
                                Spacer(Modifier.width(12.dp))
                                Column { Text("HixelS Lab", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    Text("Semua diproses di HP kamu") }
                            }
                        }
                        items(Tool.entries, span = { GridItemSpan(if (it == Tool.GPU || it == Tool.AI) 2 else 1) }) { f ->
                            val main = f == Tool.GPU || f == Tool.AI
                            Card(onClick = { tool = f }, colors = if (main) CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors()) {
                                Column(Modifier.fillMaxWidth().padding(if (main) 24.dp else 16.dp)) {
                                    Icon(f.icon, null, Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.height(12.dp)); Text(f.title, fontWeight = FontWeight.SemiBold)
                                    Text(f.desc, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    } else Column(Modifier.padding(pad).padding(16.dp)) {
                        Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)
                        ListItem({ Text("Mode gelap") }, trailingContent = { Switch(dark, { dark = it; pref.edit().putBoolean("dark", it).apply() }) })
                        ListItem({ Text("Format simpan") }, supportingContent = { Chips(formats, format) { format = it; pref.edit().putString("fmt", it).apply() } })
                        ListItem({ Text("Privasi") }, supportingContent = { Text("Tanpa izin internet. Gambar tidak keluar dari HP.") })
                    }
                }
            }
        }
    }
}

@Composable fun Chips(items: List<String>, sel: String, on: (String) -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { FilterChip(sel == it, { on(it) }, { Text(it) }) } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Editor(tool: Tool, defaultFmt: String, back: () -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var src by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var msg by remember { mutableStateOf("") }
    var scale by remember { mutableStateOf("2x") }
    var fmt by remember { mutableStateOf(if (tool == Tool.COMPRESS) "JPG" else defaultFmt) }
    var quality by remember { mutableFloatStateOf(80f) }
    var sharp by remember { mutableFloatStateOf(0.4f) }
    fun job(block: suspend () -> Unit) = scope.launch {
        busy = true; msg = ""; progress = 0f
        try { withContext(Dispatchers.Default) { block() } }
        catch (e: Throwable) { msg = if (e is OutOfMemoryError) "Memori tidak cukup. Pakai gambar lebih kecil." else e.message ?: "Gagal memproses" }
        busy = false
    }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri: Uri? ->
        if (uri != null) job {
            src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, _, _ -> d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
                .copy(Bitmap.Config.ARGB_8888, false)
            result = null
        }
    }
    // Sedang memproses: tombol kembali ditahan
    BackHandler(busy) {}
    Scaffold(topBar = { TopAppBar({ Text(tool.title) }, navigationIcon = { IconButton(back, enabled = !busy) { Icon(Icons.Default.ArrowBack, "Kembali") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Pilih gambar") }
            (result ?: src)?.let {
                val preview = remember(it) { val k = minOf(1f, 1600f / maxOf(it.width, it.height))
                    Bitmap.createScaledBitmap(it, maxOf(1, (it.width * k).toInt()), maxOf(1, (it.height * k).toInt()), true).asImageBitmap() }
                Image(preview, null, Modifier.fillMaxWidth().heightIn(max = 360.dp))
                Text("${if (result != null) "Hasil" else "Asli"}: ${it.width} × ${it.height}")
            }
            if (tool == Tool.GPU) {
                Chips(listOf("2x", "3x", "4x"), scale) { scale = it }
                Text("Ketajaman"); Slider(sharp, { sharp = it })
            }
            if (tool == Tool.COMPRESS) Chips(listOf("JPG", "WEBP"), if (fmt == "PNG") "JPG" else fmt) { fmt = it }
            if (tool == Tool.CONVERT) Chips(formats, fmt) { fmt = it }
            if (tool == Tool.COMPRESS) { Text("Kualitas ${quality.toInt()}%"); Slider(quality, { quality = it }, valueRange = 10f..100f) }
            src?.let { s ->
                Button({ job {
                    val n = if (tool == Tool.AI) 4 else if (tool == Tool.GPU) scale.dropLast(1).toInt() else 1
                    check(n == 1 || s.width.toLong() * s.height * n * n <= 36_000_000L) { "Hasil terlalu besar. Pilih skala atau gambar lebih kecil." }
                    result = when (tool) {
                        Tool.GPU -> gpuUpscale(s, n, sharp) { progress = it }
                        Tool.AI -> aiUpscale(c, s) { progress = it }
                        Tool.ROTATE, Tool.FLIP -> (result ?: s).let { b ->
                            val m = android.graphics.Matrix().apply { if (tool == Tool.ROTATE) postRotate(90f) else postScale(-1f, 1f) }
                            Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true) }
                        Tool.GRAY -> Bitmap.createBitmap(s.width, s.height, Bitmap.Config.ARGB_8888).also {
                            android.graphics.Canvas(it).drawBitmap(s, 0f, 0f, android.graphics.Paint().apply {
                                colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
                            }) }
                        else -> s
                    }
                } }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Proses") }
            }
            if (busy) { if (progress > 0f) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth()) }
            result?.let { r -> Button({ job { msg = save(c, r, fmt, quality.toInt()) } }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Simpan ke galeri") } }
            Text(msg)
        }
    }
}

fun save(c: Context, b: Bitmap, fmt: String, q: Int): String {
    val (f, ext, mime) = when (fmt) {
        "JPG" -> Triple(Bitmap.CompressFormat.JPEG, "jpg", "image/jpeg")
        "WEBP" -> Triple(Bitmap.CompressFormat.WEBP_LOSSY, "webp", "image/webp")
        else -> Triple(Bitmap.CompressFormat.PNG, "png", "image/png")
    }
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "H_${System.currentTimeMillis()}.$ext")
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HixelSLab")
    }
    val uri = c.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: error("Gagal menyimpan")
    c.contentResolver.openOutputStream(uri)!!.use { check(b.compress(f, q, it)) { "Gagal menyimpan" } }
    val kb = c.contentResolver.openAssetFileDescriptor(uri, "r")!!.use { it.length / 1024 }
    return "Tersimpan di Pictures/HixelSLab ($kb KB)"
}
