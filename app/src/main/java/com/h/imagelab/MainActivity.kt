package com.h.imagelab
import android.content.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Matrix
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import androidx.compose.ui.graphics.Color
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale

enum class Tool(val title: String, val desc: String, val icon: ImageVector) {
    GPU("Upscale GPU", "Tanpa AI, cepat", Icons.Default.Speed),
    AI("Upscale AI", "Detail 4x", Icons.Default.AutoAwesome),
    COMPRESS("Kompres", "Kecilkan file", Icons.Default.Compress),
    CONVERT("Ubah format", "PNG, JPG, WebP", Icons.Default.SwapHoriz),
    ROTATE("Putar", "90 derajat", Icons.Default.RotateRight),
    FLIP("Cermin", "Balik horizontal", Icons.Default.Flip),
    GRAY("Hitam putih", "Filter monokrom", Icons.Default.FilterBAndW),
    SEPIA("Sepia", "Nuansa lawas", Icons.Default.PhotoFilter),
    INVERT("Negatif", "Balik warna", Icons.Default.InvertColors)
}
val formats = listOf("PNG", "JPG", "WEBP")

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s); enableEdgeToEdge()
        val pref = getSharedPreferences("set", MODE_PRIVATE)
        setContent {
            var theme by remember { mutableStateOf(pref.getString("theme", "HixelS")!!) }
            var bg by remember { mutableStateOf(pref.getBoolean("bg", true)) }
            var cols by remember { mutableStateOf(pref.getString("cols", "3")!!) }
            var picked by remember { mutableStateOf<Uri?>(null) }
            var format by remember { mutableStateOf(pref.getString("fmt", "PNG")!!) }
            var tool by remember { mutableStateOf<Tool?>(null) }
            var tab by remember { mutableIntStateOf(0) }
            val base = darkColorScheme(primary = Color(0xFF3D9BFF), background = Color(0xFF1C1E45), surface = Color(0xFF1C1E45), surfaceVariant = Color(0xFF4A4C6B), surfaceContainer = Color(0xFF2B2D55), surfaceContainerHighest = Color(0xFF4A4C6B))
            val scheme = when {
                theme == "AMOLED" -> base.copy(background = Color.Black, surface = Color.Black, surfaceContainer = Color(0xFF101010))
                theme == "Material You" && android.os.Build.VERSION.SDK_INT >= 31 -> dynamicDarkColorScheme(this)
                theme == "Liquid Glass" -> base.copy(surfaceContainerHighest = Color(0x33FFFFFF), surfaceContainer = Color(0x22FFFFFF))
                else -> base
            }
            MaterialTheme(scheme) {
                val t = tool
                if (t != null) { BackHandler { tool = null }; Editor(t, format, picked) { tool = null; picked = null } }
                else Scaffold(bottomBar = {
                    NavigationBar {
                        listOf("Beranda" to Icons.Default.Home, "Galeri" to Icons.Default.PhotoLibrary, "Pengaturan" to Icons.Default.Settings).forEachIndexed { i, (n, ic) ->
                            NavigationBarItem(tab == i, { tab = i }, { Icon(ic, null) }, label = { Text(n) })
                        }
                    }
                }) { pad ->
                    if (tab == 1) Box(Modifier.padding(pad)) { Gallery(cols.toInt()) { picked = it; tool = Tool.GPU } }
                    else if (tab == 0) LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(pad), contentPadding = PaddingValues(16.dp),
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
                    } else Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Pengaturan", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Box(Modifier.fillMaxWidth().aspectRatio(1.1f).clip(RoundedCornerShape(28.dp))) {
                            Image(painterResource(R.drawable.credit), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Column(Modifier.fillMaxWidth().align(Alignment.BottomStart).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))).padding(20.dp)) {
                                Text("HixelS Lab 2.1", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("By Navt · @navt.ooh ", color = Color.White)
                                    val tt = resources.getIdentifier("tiktok", "drawable", packageName)
                                    if (tt != 0) Image(painterResource(tt), "TikTok", Modifier.size(18.dp)) else Text("(TikTok)", color = Color.White)
                                }
                                Text("Art: tuanzioo", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Setting("Tema", Icons.Default.Palette) { Chips(listOf("HixelS", "Material You", "Liquid Glass", "AMOLED"), theme) { theme = it; pref.edit().putString("theme", it).apply() } }
                        Setting("Format simpan", Icons.Default.Image) { Chips(formats, format) { format = it; pref.edit().putString("fmt", it).apply() } }
                        Setting("Kolom galeri", Icons.Default.GridView) { Chips(listOf("3", "4", "5"), cols) { cols = it; pref.edit().putString("cols", it).apply() } }
                        Setting("Tetap proses saat ditutup", Icons.Default.Sync) { Switch(bg, { bg = it; pref.edit().putBoolean("bg", it).apply() }) }
                        Setting("Privasi", Icons.Default.Lock) { Text("Tanpa izin internet") }
                    }
                }
            }
        }
    }
}

@Composable fun Setting(title: String, icon: ImageVector, body: @Composable () -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp)); Text(title, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(8.dp)); body()
    }
}

@Composable fun Chips(items: List<String>, sel: String, on: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { FilterChip(sel == it, { on(it) }, { Text(it) }) } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Editor(tool: Tool, defaultFmt: String, start: Uri?, back: () -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current
    var src by remember { mutableStateOf<Bitmap?>(null) }
    val busy = Work.busy; val result = Work.result
    fun load(uri: Uri) = Work.run(c) {
        val b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, _, _ -> d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }.copy(Bitmap.Config.ARGB_8888, false)
        src = b; Work.before = Work.small(b); Work.result = null
    }
    LaunchedEffect(Unit) { if (!Work.busy) { Work.result = null; Work.before = null; Work.msg = ""; start?.let { load(it) } } }
    var scale by remember { mutableStateOf("2x") }
    var fmt by remember { mutableStateOf(if (tool == Tool.COMPRESS) "JPG" else defaultFmt) }
    var quality by remember { mutableFloatStateOf(80f) }
    var sharp by remember { mutableFloatStateOf(0.4f) }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri: Uri? -> if (uri != null) load(uri) }
    // Sedang memproses: tombol kembali ditahan
    Scaffold(topBar = { TopAppBar({ Text(tool.title) }, navigationIcon = { IconButton(back) { Icon(Icons.Default.ArrowBack, "Kembali") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Pilih gambar") }
            val shown = if (busy) Work.live ?: Work.before else Work.before
            if (result != null && !busy) Compare(Work.before!!, remember(result) { Work.small(result) })
            else shown?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 360.dp)) }
            src?.let { Text("Asli ${it.width} × ${it.height}" + (result?.let { r -> ", hasil ${r.width} × ${r.height}" } ?: "")) }
            if (tool == Tool.GPU) {
                Text("Skala $scale" + (src?.let { " (${it.width * scale.dropLast(1).toInt()} × ${it.height * scale.dropLast(1).toInt()})" } ?: ""))
                Chips(listOf("2x", "3x", "4x"), scale) { scale = it }
                Text("Ketajaman ${(sharp * 100).toInt()}%"); Slider(sharp, { sharp = it })
            }
            if (tool == Tool.COMPRESS) Chips(listOf("JPG", "WEBP"), if (fmt == "PNG") "JPG" else fmt) { fmt = it }
            if (tool == Tool.CONVERT) Chips(formats, fmt) { fmt = it }
            if (tool == Tool.COMPRESS) { Text("Kualitas ${quality.toInt()}%"); Slider(quality, { quality = it }, valueRange = 10f..100f) }
            src?.let { s ->
                Button({ Work.run(c) {
                    val n = if (tool == Tool.AI) 4 else if (tool == Tool.GPU) scale.dropLast(1).toInt() else 1
                    check(n == 1 || s.width.toLong() * s.height * n * n <= 36_000_000L) { "Hasil terlalu besar. Pilih skala atau gambar lebih kecil." }
                    var last = 0L
                    val step: (Float, Bitmap) -> Unit = { p, o -> ensureActive(); Work.progress = p
                        if (System.currentTimeMillis() - last > 300) { Work.live = Work.small(o); last = System.currentTimeMillis() } }
                    val out = when (tool) {
                        Tool.GPU -> gpuUpscale(s, n, sharp, step)
                        Tool.AI -> aiUpscale(c, s, step)
                        Tool.ROTATE, Tool.FLIP -> s.let { b ->
                            val m = Matrix().apply { if (tool == Tool.ROTATE) postRotate(90f) else postScale(-1f, 1f) }
                            Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true) }
                        Tool.GRAY -> Bitmap.createBitmap(s.width, s.height, Bitmap.Config.ARGB_8888).also {
                            Canvas(it).drawBitmap(s, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }) }
                        Tool.SEPIA, Tool.INVERT -> Bitmap.createBitmap(s.width, s.height, Bitmap.Config.ARGB_8888).also {
                            val m = if (tool == Tool.INVERT) floatArrayOf(-1f,0f,0f,0f,255f, 0f,-1f,0f,0f,255f, 0f,0f,-1f,0f,255f, 0f,0f,0f,1f,0f)
                                else floatArrayOf(.39f,.77f,.19f,0f,0f, .35f,.69f,.17f,0f,0f, .27f,.53f,.13f,0f,0f, 0f,0f,0f,1f,0f)
                            Canvas(it).drawBitmap(s, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(m) }) }
                        else -> s
                    }
                    Work.result = out; Work.msg = save(c.applicationContext, out, fmt, quality.toInt())
                } }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Proses") }
            }
            if (busy) { LinearProgressIndicator({ Work.progress }, Modifier.fillMaxWidth()); Text("${(Work.progress * 100).toInt()}%"); TextButton({ Work.cancel() }) { Text("Batalkan") } }
            Text(Work.msg)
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
