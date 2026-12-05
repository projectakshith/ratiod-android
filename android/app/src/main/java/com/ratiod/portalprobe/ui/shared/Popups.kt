package com.ratiod.portalprobe.ui.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.NativeBackend
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.backPreview
import com.ratiod.portalprobe.ui.common.blockTouches
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberPredictiveBack
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.rememberTxtStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

/** backdrop-filter: blur(r) over the app. */
@Composable
private fun Modifier.blurBehind(haze: HazeState, radius: Dp): Modifier {
    val style = remember(radius) { HazeBlurStyle { blurRadius(radius); backgroundColor(Color.Transparent); noiseFactor(0f) } }
    return this.hazeBlur(HazeInput.Sources(haze), style)
}

/**
 * A centred modal: dimmed, blurred backdrop that dismisses on tap, and a card that comes in
 * with [enter]/[exit]. Back (predictive) dismisses too.
 */
@Composable
private fun CenterModal(
    open: Boolean,
    haze: HazeState,
    onDismiss: () -> Unit,
    scrim: Color,
    blur: Dp,
    backdropMs: Int,
    padding: Dp,
    spring: Boolean,
    card: @Composable (Modifier) -> Unit,
) {
    val back = rememberPredictiveBack(open, onDismiss)
    AnimatedVisibility(open, enter = fadeIn(tween(backdropMs)), exit = fadeOut(tween(backdropMs))) {
        Box(Modifier.fillMaxSize().blurBehind(haze, blur).background(scrim).tap(onClick = onDismiss))
    }
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        val ease = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
        AnimatedVisibility(
            open,
            enter = if (spring) fadeIn(framerSpring(25f, 300f)) + scaleIn(framerSpring(25f, 300f), 0.9f) + slideInVertically(framerSpring(25f, 300f)) { 60 }
            else fadeIn(tween(300, easing = ease)) + scaleIn(tween(300, easing = ease), 0.95f) + slideInVertically(tween(300, easing = ease)) { 60 },
            exit = if (spring) fadeOut(framerSpring(25f, 300f)) + scaleOut(framerSpring(25f, 300f), 0.9f) + slideOutVertically(framerSpring(25f, 300f)) { 60 }
            else fadeOut(tween(300, easing = ease)) + scaleOut(tween(300, easing = ease), 0.95f) + slideOutVertically(tween(300, easing = ease)) { 36 },
        ) { card(Modifier.backPreview(back).blockTouches()) }
    }
}

// ---------------------------------------------------------------- AnnouncementToast.tsx

private class Announcement(val id: String, val text: String, val image: String?, val files: List<Pair<String, String>>)

@Composable
fun AnnouncementToast(haze: HazeState) {
    val data by AppState.userData.collectAsState()
    val hasUser = data != null
    var ann by remember { mutableStateOf<Announcement?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(hasUser) {
        if (!hasUser) return@LaunchedEffect
        val res = runCatching { NativeBackend.fetch("/api/announcements") }.getOrNull() ?: return@LaunchedEffect
        if (!res.ok) return@LaunchedEffect
        val body: JsonElement = res.body
        val latest = body["latest"] ?: body
        val id = latest["id"].strOrNull ?: return@LaunchedEffect
        if (Storage.get("ratio_last_announcement_id") == id) return@LaunchedEffect
        ann = Announcement(
            id, latest["text"].str ?: "", latest["image_url"].strOrNull?.takeIf { it.isNotEmpty() },
            latest["files"].list.mapNotNull { f -> f["url"].strOrNull?.takeIf { com.ratiod.portalprobe.ui.common.isSafeHttpsUrl(it) }?.let { (f["name"].str ?: it) to it } },
        )
        visible = true
    }
    val dismiss = {
        ann?.let { Storage.set("ratio_last_announcement_id", it.id) }
        visible = false
    }
    val c = R8.colors
    val uri = LocalUriHandler.current
    CenterModal(visible, haze, dismiss, Color.Black.copy(alpha = 0.6f), 4.dp, 300, 16.dp, spring = true) { m ->
        val a = ann ?: return@CenterModal
        val shape = RoundedCornerShape(32.dp)
        Column(
            m.widthIn(max = 448.dp).fillMaxWidth().heightIn(max = 760.dp)
                .shadow(24.dp, shape).clip(shape).background(c.card).border(1.dp, c.border, shape)
                .verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LucideIcon(Lucide.Megaphone, c.highlight, size = 18.dp)
                        Txt("announcement", 20f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.025f, case = Case.Lower)
                    }
                    Txt("from the devs", 9f, c.muted, Modifier.padding(top = 2.dp), weight = FontWeight.Bold, tracking = 0.3f, case = Case.Upper)
                }
                Box(Modifier.size(36.dp).clip(CircleShape).border(1.dp, c.border, CircleShape).pressTap { Haptics.light(); dismiss() }, contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, c.muted, size = 16.dp)
                }
            }
            if (a.text.isNotEmpty()) Txt(
                a.text, 12f, c.text,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(16.dp),
                weight = FontWeight.Medium, leading = 1.625f,
            )
            a.image?.let { url ->
                val s = RoundedCornerShape(16.dp)
                Box(Modifier.fillMaxWidth().heightIn(max = 288.dp).clip(s).border(1.dp, c.border, s).background(Color.Black.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                    AsyncImage(url, "Announcement banner", Modifier.fillMaxWidth().heightIn(max = 288.dp), contentScale = ContentScale.Fit)
                }
            }
            if (a.files.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("attached files", 9f, c.muted, Modifier.padding(start = 4.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.3f, case = Case.Upper)
                a.files.forEach { (name, url) ->
                    val s = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(s).background(c.surface).border(1.dp, c.border, s)
                            .pressTap(0.99f) { runCatching { uri.openUri(url) } }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LucideIcon(Lucide.Download, c.highlight, size = 14.dp)
                            Txt(name, 12f, c.text, role = FontRole.Mono, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        LucideIcon(Lucide.ExternalLink, c.muted, Modifier.padding(start = 8.dp), size = 14.dp)
                    }
                }
            }
            Txt(
                "say less", 11f, c.bg,
                Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.emphasis)
                    .pressTap(0.98f) { Haptics.light(); dismiss() }.padding(vertical = 14.dp),
                weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper, align = TextAlign.Center,
            )
        }
    }
}

// ---------------------------------------------------------------- FeedbackPopup.tsx

@Composable
fun FeedbackPopup(haze: HazeState) {
    var visible by remember { mutableStateOf(false) }
    var rating by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("idle") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (Storage.get("ratiod_feedback_seen") != null) return@LaunchedEffect
        if (Storage.get("ratio_data") == null) return@LaunchedEffect
        val first = Storage.get("ratiod_first_login_ts")?.toLongOrNull() ?: 0L
        if (first == 0L) { Storage.set("ratiod_first_login_ts", System.currentTimeMillis().toString()); return@LaunchedEffect }
        // nothing ever writes ratiod_session_count, so like the web this stays at 1 and never shows
        val sessions = Storage.get("ratiod_session_count")?.toIntOrNull() ?: 1
        val days = (System.currentTimeMillis() - first) / 86_400_000.0
        if (sessions < 3 || days < 2) return@LaunchedEffect
        delay(15000)
        visible = true
    }
    val dismiss = { Storage.set("ratiod_feedback_seen", "true"); visible = false }
    fun submit() {
        if (rating == 0 || status == "sending") return
        status = "sending"
        scope.launch {
            val ok = runCatching { NativeBackend.fetch("/feedback").ok }.getOrDefault(false)
            if (ok) {
                status = "sent"
                Storage.set("ratiod_feedback_seen", "true")
                val n = Storage.get("ratiod_feedback_count")?.toIntOrNull() ?: 0
                Storage.set("ratiod_feedback_count", (n + 1).toString())
                delay(2200); visible = false
            } else status = "error"
        }
    }
    val c = R8.colors
    CenterModal(visible, haze, dismiss, Color.Black.copy(alpha = 0.5f), 6.dp, 200, 24.dp, spring = false) { m ->
        val shape = RoundedCornerShape(24.dp)
        Box(m.widthIn(max = 360.dp).fillMaxWidth().shadow(24.dp, shape).clip(shape).background(c.bg).border(1.dp, c.border, shape)) {
            if (status == "sent") Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("dropped.", 35f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Lower)
                Txt("we got it. thanks gng.", 11f, c.muted)
            } else Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                PopupHeader("give sum feedback gng", "we'll grab your name with this", null, dismiss)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    (1..5).forEach { s ->
                        val on = s <= rating
                        val col by animateColorAsState(if (on) c.highlight else c.border, tween(120), label = "star")
                        Box(Modifier.pressTap { Haptics.selection(); rating = s }.padding(4.dp)) {
                            LucideIcon(Lucide.Star, col, size = 24.dp, strokeWidth = 1.5f, fill = if (on) col else Color.Transparent)
                        }
                    }
                }
                // bg-theme-bg/60 and focus:border-theme-text/40 aren't generated: plain border box
                val style = rememberTxtStyle(12f, c.text)
                BasicTextField(
                    message, { message = it },
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
                    textStyle = style, cursorBrush = SolidColor(c.text), minLines = 3, maxLines = 3,
                    decorationBox = { inner ->
                        Box {
                            if (message.isEmpty()) Txt("show some love or roast us", 12f, com.ratiod.portalprobe.ui.common.PlaceholderGray)
                            inner()
                        }
                    },
                )
                if (status == "error") Txt("something went cooked. try again.", 10f, c.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val disabled = rating == 0 || status == "sending"
                    Txt(
                        if (status == "sending") "dropping..." else "drop it", 10f, c.bg,
                        Modifier.weight(2f).alpha(if (disabled) 0.4f else 1f).clip(RoundedCornerShape(12.dp)).background(c.emphasis)
                            .pressTap(0.98f, enabled = !disabled) { Haptics.medium(); submit() }.padding(vertical = 10.dp),
                        weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center,
                    )
                    SkipButton(Modifier.weight(1f), dismiss)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- CommunityPopup.tsx

private const val WHATSAPP_GROUP = "https://chat.whatsapp.com/D7wymoQ1zrQKqf4Qs4gw91"
private val WhatsappGreen = Color(0xFF25D366)

@Composable
fun CommunityPopup(haze: HazeState) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (Storage.get("ratiod_community_seen") != null) return@LaunchedEffect
        if (Storage.get("ratio_data") == null) return@LaunchedEffect
        if (Storage.get("ratiod_feedback_seen") == null) return@LaunchedEffect
        delay(5000)
        visible = true
    }
    val dismiss = { Storage.set("ratiod_community_seen", "true"); visible = false }
    val uri = LocalUriHandler.current
    val c = R8.colors
    CenterModal(visible, haze, dismiss, Color.Black.copy(alpha = 0.5f), 6.dp, 200, 24.dp, spring = false) { m ->
        val shape = RoundedCornerShape(24.dp)
        Column(
            m.widthIn(max = 360.dp).fillMaxWidth().shadow(24.dp, shape).clip(shape).background(c.bg).border(1.dp, c.border, shape).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            PopupHeader("join the gng", "fun · studies · feature drops · bug reports", {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x1525D366)), contentAlignment = Alignment.Center) {
                    WhatsappIcon(WhatsappGreen, 20.dp)
                }
            }, dismiss)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("ratio'd has a chill community with really cool ppl.", 13f, c.muted, leading = 1.375f, align = TextAlign.Center)
                Txt("drop feedback, suggest features, report bugs, or just connect with ppl.", 13f, c.muted, leading = 1.375f, align = TextAlign.Center)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt(
                    "join", 10f, Color.White,
                    Modifier.weight(2f).clip(RoundedCornerShape(12.dp)).background(WhatsappGreen)
                        .pressTap(0.98f) {
                            Haptics.medium()
                            Storage.set("ratiod_community_seen", "true")
                            runCatching { uri.openUri(WHATSAPP_GROUP) }
                            visible = false
                        }.padding(vertical = 10.dp),
                    weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center,
                )
                SkipButton(Modifier.weight(1f), dismiss)
            }
        }
    }
}

@Composable
private fun PopupHeader(title: String, sub: String, lead: (@Composable () -> Unit)?, onClose: () -> Unit) {
    val c = R8.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            lead?.invoke()
            Column {
                // h3 has no colour class: it inherits the page text colour
                Txt(title, 21f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1.25f, case = Case.Lower)
                Txt(sub, 10f, c.muted, Modifier.padding(top = 2.dp))
            }
        }
        Box(Modifier.offset(x = 4.dp, y = (-4).dp).clip(RoundedCornerShape(12.dp)).tap { Haptics.light(); onClose() }.padding(6.dp)) {
            LucideIcon(Lucide.X, c.muted, size = 15.dp)
        }
    }
}

/** bg-theme-text/5 isn't generated: just the border. */
@Composable
private fun SkipButton(modifier: Modifier, onClick: () -> Unit) {
    val c = R8.colors
    Txt(
        "skip", 10f, c.muted,
        modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, c.border, RoundedCornerShape(12.dp))
            .pressTap(0.98f) { Haptics.light(); onClick() }.padding(vertical = 10.dp),
        weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center,
    )
}

private val WhatsappPath = PathParser().parsePathString(
    "M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A11.815 11.815 0 0012.05 0C5.495 0 .16 5.335.157 11.892c0 2.096.547 4.142 1.588 5.945L.057 24l6.305-1.654a11.882 11.882 0 005.683 1.448h.005c6.554 0 11.89-5.335 11.893-11.893a11.821 11.821 0 00-3.48-8.413z",
).toPath()

@Composable
private fun WhatsappIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(WhatsappPath, color)
        }
    }
}
