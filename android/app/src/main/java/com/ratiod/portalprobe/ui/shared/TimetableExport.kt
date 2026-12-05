package com.ratiod.portalprobe.ui.shared

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.logic.ClassEntry
import com.ratiod.portalprobe.logic.CustomClasses
import com.ratiod.portalprobe.logic.buildCourseMap
import com.ratiod.portalprobe.logic.parseTimetableTime
import com.ratiod.portalprobe.logic.processSchedule
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.SystemBackHandler
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File

/** TimetablePreviewModal: the weekly grid rendered at 1200×800 @3x, then download/share. */
object TimetableExport {
    val open = MutableStateFlow(false)
}

private val SKY = Color(0xFF0EA5E9)
private const val EXPORT_W = 1200
private const val EXPORT_H = 800

// ---------------------------------------------------------------- the export canvas

private class Grid(val days: List<Int>, val times: List<String>, val cells: Map<Int, Map<String, ClassEntry?>>)

/** ExportTimetable's data: the stored schedule with custom classes merged in, days 1–5, slots before 16:50. */
private fun buildGrid(data: JsonObject?): Grid {
    val initial = (data["timetable"] ?: data["schedule"]).obj ?: JsonObject(emptyMap())
    val custom = CustomClasses.load()
    val merged: JsonElement = if (custom.isEmpty()) initial else {
        val out = initial.toMutableMap()
        for ((dayNum, list) in custom) {
            val dayKey = "Day $dayNum"
            val day = (out[dayKey].obj ?: JsonObject(emptyMap())).toMutableMap()
            (list as? kotlinx.serialization.json.JsonArray)?.forEach { cls ->
                val t = (cls.obj?.get("time") as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@forEach
                day[t] = cls
            }
            out[dayKey] = JsonObject(day)
        }
        JsonObject(out)
    }
    val courseMap = buildCourseMap(data)
    val days = listOf(1, 2, 3, 4, 5)
    val slotsByDay = days.map { d -> processSchedule(merged, d, 0, courseMap).filterIsInstance<ClassEntry>() }
    val timeMap = LinkedHashMap<String, Int>()
    slotsByDay.forEach { list -> list.forEach { s -> if (s.time.isNotEmpty() && s.time !in timeMap) timeMap[s.time] = parseTimetableTime(s.time.split("-")[0].trim()) } }
    val sorted = timeMap.entries.sortedBy { it.value }.map { it.key }
    val cutoff = parseTimetableTime("16:50")
    val shown = sorted.filter { parseTimetableTime(it.split("-")[0].trim()) < cutoff }
    val cells = days.associateWith { d -> sorted.associateWith { t -> slotsByDay[d - 1].firstOrNull { it.time == t } } }
    return Grid(days, shown, cells)
}

private fun startOf(t: String) = t.split("-")[0].trim()
private fun endOf(t: String) = t.split("-").getOrNull(1)?.trim() ?: ""

@Composable
private fun ExportTimetable(grid: Grid) {
    val c = R8.colors
    val cell = RoundedCornerShape(12.dp)
    Box(Modifier.requiredSize(EXPORT_W.dp, EXPORT_H.dp).background(c.bg)) {
        Column(
            Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // time header bar
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(60.dp).alpha(0.2f).padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.Clock, c.text, size = 16.dp)
                }
                grid.times.forEach { t ->
                    Column(
                        Modifier.weight(1f).shadow(1.dp, cell).clip(cell).background(c.surface).border(1.dp, c.border, cell).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Txt(startOf(t), 12f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                        Box(Modifier.padding(vertical = 4.dp).size(8.dp, 1.dp).clip(CircleShape).background(c.border))
                        Txt(endOf(t), 10f, c.muted, weight = FontWeight.Bold, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                    }
                }
            }
            // rows
            Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                grid.days.forEach { day ->
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier.width(60.dp).fillMaxHeight().shadow(1.dp, cell).clip(cell).background(c.surface).border(1.dp, c.border, cell),
                            contentAlignment = Alignment.Center,
                        ) { Txt(day.toString(), 20f, c.text, weight = FontWeight.Black, role = FontRole.Heading, leading = 1f) }
                        grid.times.forEach { t ->
                            Box(Modifier.weight(1f).fillMaxHeight()) { CompactSlot(grid.cells[day]?.get(t)) }
                        }
                    }
                }
            }
        }

        // ratio'd + url, bottom left
        Column(Modifier.align(Alignment.BottomStart).padding(start = 32.dp, bottom = 24.dp)) {
            Txt("ratio'd", 32f, c.text, Modifier.alpha(0.6f), role = FontRole.Urbanosta, tracking = -0.025f, leading = 1f)
            Txt("www.getratiod.lol", 10f, c.muted, Modifier.alpha(0.5f).offset(y = (-4).dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, leading = 1f, case = Case.Lower)
        }
        // watermark, bottom right
        Txt(
            "timetable", 48f, c.text, Modifier.align(Alignment.BottomEnd).padding(end = 32.dp, bottom = 24.dp).alpha(0.8f),
            tracking = -4f / 48f, leading = 1f, case = Case.Lower,
        )
    }
}

@Composable
private fun CompactSlot(slot: ClassEntry?) {
    val c = R8.colors
    val shape = RoundedCornerShape(12.dp)
    if (slot == null) {
        val col = c.text.copy(alpha = 0.15f)
        Canvas(Modifier.fillMaxSize()) {
            val w = 1.5.dp.toPx()
            drawRoundRect(
                col, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                cornerRadius = CornerRadius(12.dp.toPx() - w / 2),
                style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * w, 3 * w))),
            )
        }
        return
    }
    val lab = slot.type == "lab"
    val box = if (lab) Modifier.clip(shape).background(SKY.copy(alpha = 0.05f)).border(1.5.dp, SKY.copy(alpha = 0.3f), shape)
        else Modifier.shadow(1.dp, shape).clip(shape).background(c.card).border(1.5.dp, c.border, shape)
    Column(Modifier.fillMaxSize().then(box).padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(slot.name, 12f, if (lab) SKY else c.text, weight = FontWeight.Black, role = FontRole.Heading,
                tracking = -0.025f, leading = 1.1f, case = Case.Upper, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Txt(slot.faculty, 9f, if (lab) SKY else c.muted, Modifier.alpha(0.6f), weight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
        // text-theme-muted/60 isn't a generated class: the room inherits the text colour
        Txt(slot.room, 10f, c.text, Modifier.padding(top = 2.dp), weight = FontWeight.Black, case = Case.Upper, maxLines = 1, softWrap = false)
    }
}

// ---------------------------------------------------------------- save / share

private fun fileName() = "ratio-d-timetable-${System.currentTimeMillis()}.png"

private suspend fun savePng(ctx: Context, bmp: Bitmap): Boolean = withContext(Dispatchers.IO) {
    if (Build.VERSION.SDK_INT < 29) return@withContext false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName())
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ratio'd")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = ctx.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
    try {
        resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: error("no stream")
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        true
    } catch (_: Exception) {
        resolver.delete(uri, null, null); false
    }
}

private suspend fun sharePng(ctx: Context, bmp: Bitmap) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        File(dir, fileName()).also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(send, "My Timetable").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

// ---------------------------------------------------------------- the modal

@Composable
fun TimetablePreviewModal(haze: HazeState) {
    val open by TimetableExport.open.collectAsState()
    val close = { TimetableExport.open.value = false }
    SystemBackHandler(open) { close() }
    val c = R8.colors

    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        val style = remember { HazeBlurStyle { blurRadius(12.dp); backgroundColor(Color.Transparent); noiseFactor(0f) } }
        Box(Modifier.fillMaxSize().hazeBlur(HazeInput.Sources(haze), style).background(Color.Black.copy(alpha = 0.8f)).tap(onClick = close))
    }
    if (!open) return

    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by AppState.userData.collectAsState()
    val grid = remember(data) { buildGrid(data) }
    val layer = rememberGraphicsLayer()
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var generating by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(600)
        image = runCatching { layer.toImageBitmap() }.getOrNull()
        generating = false
    }

    // the off-screen render: laid out at 1200×800 css px with density 3, recorded but never drawn
    Box(Modifier.size(0.dp)) {
        CompositionLocalProvider(LocalDensity provides Density(3f, 1f)) {
            Box(Modifier.requiredSize(EXPORT_W.dp, EXPORT_H.dp).drawWithContent { layer.record { this@drawWithContent.drawContent() } }) {
                ExportTimetable(grid)
            }
        }
    }

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, com.ratiod.portalprobe.ui.common.framerSpring(25f, 300f)) }
    val screenH = LocalConfiguration.current.screenHeightDp
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(32.dp)
        Column(
            Modifier.widthIn(max = 576.dp).fillMaxWidth().heightIn(max = (screenH * 0.9f).dp)
                .graphicsLayer {
                    alpha = enter.value.coerceIn(0f, 1f)
                    val s = 0.95f + 0.05f * enter.value; scaleX = s; scaleY = s
                    translationY = (1f - enter.value) * 15f * density
                }
                .shadow(25.dp, shape).clip(shape).background(c.bg).border(1.dp, c.border, shape)
                .tap { },
        ) {
            // header
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt("timetable preview", 18f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f)
                    Txt("your weekly grind, perfectly captured.", 12f, c.muted, weight = FontWeight.Bold)
                }
                Box(
                    Modifier.clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape)
                        .pressTap(0.9f) { close() }.padding(8.dp),
                ) { LucideIcon(Lucide.X, c.muted, size = 18.dp) }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))

            // body
            Box(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 260.dp).padding(16.dp), contentAlignment = Alignment.Center) {
                val img = image
                when {
                    generating -> Column(Modifier.padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val spin by rememberSpin()
                        LucideIcon(Lucide.Loader2, c.emphasis, Modifier.rotate(spin), size = 32.dp)
                        Txt("generating high-res preview...", 12f, c.muted, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                    }
                    img != null -> {
                        val r = RoundedCornerShape(16.dp)
                        Image(
                            img, "Timetable Preview",
                            Modifier.fillMaxWidth().heightIn(max = (screenH * 0.6f).dp).shadow(4.dp, r).clip(r).border(1.dp, c.border, r),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    else -> Txt("Failed to render preview.", 14f, Color(0xFFF87171), weight = FontWeight.Bold)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))

            // actions
            val ready = !generating && image != null
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportButton("download", Lucide.Download, c.emphasis, c.bg, null, ready, Modifier.weight(1f)) {
                    val bmp = image?.asAndroidBitmap() ?: return@ExportButton
                    scope.launch {
                        if (savePng(ctx, bmp)) { Haptics.success(); Toast.makeText(ctx, "saved to pictures", Toast.LENGTH_SHORT).show() }
                        else sharePng(ctx, bmp) // pre-Q has no permission-free gallery write: hand it to the share sheet
                    }
                }
                ExportButton("share", Lucide.Share2, c.surface, c.text, c.border, ready, Modifier.weight(1f)) {
                    val bmp = image?.asAndroidBitmap() ?: return@ExportButton
                    scope.launch { runCatching { sharePng(ctx, bmp) } }
                }
            }
        }
    }
}

@Composable
private fun ExportButton(
    label: String, icon: com.ratiod.portalprobe.ui.icons.LucideIconData, bg: Color, fg: Color, border: Color?,
    enabled: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.alpha(if (enabled) 1f else 0.5f).pressTap(0.95f, enabled) { Haptics.selection(); onClick() }
            .shadow(if (border == null) 4.dp else 1.dp, shape).clip(shape).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LucideIcon(icon, fg, size = 14.dp)
        Txt(label, 11f, fg, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
    }
}
