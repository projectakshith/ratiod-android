package com.ratiod.portalprobe.ui.shared

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.drawscope.scale as drawScale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.ratiod.portalprobe.ui.common.backPreview
import com.ratiod.portalprobe.ui.common.rememberPredictiveBack
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.AppUpdater
import com.ratiod.portalprobe.data.NativeBackend
import com.ratiod.portalprobe.data.Notifications
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.UpdateInfo
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.ui.avatar.UserAvatar
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.EaseIn
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.onboarding.PrivacyProtocol
import com.ratiod.portalprobe.ui.theme.COLOR_THEMES
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.ColorTheme
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Fonts
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.ThemeMeta
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.UiStyle
import com.ratiod.portalprobe.ui.theme.buildTheme
import com.ratiod.portalprobe.ui.theme.getThemeDisplayName
import com.ratiod.portalprobe.ui.theme.parseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** panelVariants ease [0.6, 0.05, 0.01, 0.9] */
private val PanelEase = CubicBezierEasing(0.6f, 0.05f, 0.01f, 0.9f)
private const val WHATSAPP_URL = "https://chat.whatsapp.com/D7wymoQ1zrQKqf4Qs4gw91"

/** shared/SettingsPage.tsx: full-screen panel sliding in from the left. */
@Composable
fun SettingsPage(open: Boolean, onClose: () -> Unit) {
    AnimatedVisibility(open, enter = fadeIn(tween(500)), exit = fadeOut(tween(300))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).tap(onClick = onClose))
    }
    AnimatedVisibility(
        open,
        enter = slideInHorizontally(tween(700, easing = PanelEase)) { -it },
        exit = slideOutHorizontally(tween(400, easing = EaseIn)) { -it },
    ) {
        val back = rememberPredictiveBack(open, onClose)
        Box(Modifier.backPreview(back)) { SettingsContent(onClose) }
    }
}

@Composable
private fun SettingsContent(onBack: () -> Unit) {
    val c = R8.colors
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val data by AppState.userData.collectAsState()
    val custom by AppState.customDisplayName.collectAsState()
    val seed by AppState.profileSeed.collectAsState()
    val theme by AppState.theme.collectAsState()
    val updating by AppState.isUpdating.collectAsState()
    val profile = data["profile"].obj
    val name = custom.ifBlank { profile["name"].strOrNull ?: "Student" }

    var editing by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf("") }
    var tempSeed by remember { mutableStateOf(seed) }
    var notifEnabled by remember { mutableStateOf(Notifications.getPreference()) }
    var askExact by remember { mutableStateOf(false) }
    var showThemes by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showCard by remember { mutableStateOf(false) }
    var showDrops by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    var showCourses by remember { mutableStateOf(false) }
    var showWhatsNew by remember { mutableStateOf(false) }

    fun enableNotifs() {
        Notifications.setPreference(true)
        notifEnabled = true
        if (!Notifications.canScheduleExact() && Notifications.exactAlarmSettingsIntent() != null) askExact = true
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) enableNotifs() else notifEnabled = false
    }
    fun toggleNotifs() {
        Haptics.selection()
        when {
            notifEnabled -> { Notifications.setPreference(false); notifEnabled = false }
            Notifications.hasPermission() -> enableNotifs()
            Build.VERSION.SDK_INT >= 33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun apply() {
        if (tempName.isNotBlank()) AppState.setCustomDisplayName(tempName.trim())
        AppState.setProfileSeed(tempSeed)
        editing = false
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(Modifier.safePadding(top = 48.dp, gap = 16.dp).padding(horizontal = 24.dp).padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BackButton(onBack)
            Txt("Settings", 26f, c.text, weight = FontWeight.SemiBold, tracking = -0.025f)
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(48.dp)) {
            AnimatedContent(editing, transitionSpec = {
                (fadeIn(tween(250)) + slideInVertically(tween(250)) { 30 }) togetherWith (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -30 })
            }, label = "profile") { isEditing ->
                if (!isEditing) Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(c.surface)) { UserAvatar(seed, Modifier.fillMaxSize()) }
                        Column {
                            Txt(name.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }, 20f, c.text, weight = FontWeight.SemiBold, leading = 1.4f)
                            Txt(profile["regNo"].strOrNull ?: "Student Account", 12f, c.muted, tracking = 0.1f, case = Case.Upper)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PillButton(Lucide.Pencil, "Edit Profile", Modifier.weight(1f)) {
                            tempName = name.split(" ").first().lowercase(); tempSeed = seed; editing = true
                        }
                        PillButton(Lucide.User, "Profile Card", Modifier.weight(1f)) { if (profile != null) showCard = true }
                    }
                } else ProfileEditor(tempName, { tempName = it }, tempSeed, {
                    tempSeed = java.lang.Long.toString((Math.random() * Long.MAX_VALUE).toLong(), 36).take(6); Haptics.light()
                }, ::apply) { editing = false; tempName = "" }
            }

            Section("Dashboard") {
                SettingItem(Lucide.Bell, "Notifications", toggle = true, active = notifEnabled, onClick = ::toggleNotifs)
                SettingItem(Lucide.Palette, "Select Theme", value = getThemeDisplayName(theme)) { showThemes = true }
                SettingItem(Lucide.BookOpen, "Course Details") { showCourses = true }
                SettingItem(Lucide.Cloud, "Sync Data", value = if (updating) "Syncing..." else null) { AppState.refreshAsync() }
                SettingItem(Lucide.Clock, "History Log") { AppState.isUpdateHistoryOpen.value = true }
            }
            Section("Discover") {
                SettingItem(Lucide.Megaphone, "Dev Drops") { showDrops = true }
                SettingItem(Lucide.PartyPopper, "What's New") { showWhatsNew = true }
                SettingItem(Lucide.Download, "Check for Updates") { showUpdate = true }
                SettingItem(Lucide.MessageSquare, "Feedback") { showFeedback = true }
                SettingItem(Lucide.Lock, "Privacy") { showPrivacy = true }
                SettingItem(null, "WhatsApp Community") { uri.openUri(WHATSAPP_URL) }
            }
        }

        Column(Modifier.fillMaxWidth().background(c.bg).drawBehindLine(c.border).safePadding(bottom = 24.dp, gap = 16.dp).padding(horizontal = 24.dp).padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.emphasis).pressTap(0.95f) { Haptics.medium(); AppState.logout() }.padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                LucideIcon(Lucide.LogOut, c.bg, size = 20.dp)
                Txt("Log Out", 16f, c.bg, weight = FontWeight.Bold)
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row {
                    Txt("ratio'd is open source on ", 12f, c.muted)
                    Txt("github", 12f, c.text, Modifier.tap { uri.openUri("https://github.com/projectakshith/ratio-d") }, weight = FontWeight.Bold)
                }
                Row {
                    Txt("made by ", 12f, c.muted)
                    Txt("Akshith Rajesh", 12f, c.text, Modifier.tap { uri.openUri("https://www.instagram.com/akshithfilms/") })
                    Txt(" and ", 12f, c.muted)
                    Txt("Prethiv Sriman D", 12f, c.text, Modifier.tap { uri.openUri("https://www.instagram.com/_prethiv/") })
                }
            }
        }
    }

    if (askExact) ExactAlarmDialog(onDismiss = { askExact = false }) {
        askExact = false
        Notifications.exactAlarmSettingsIntent()?.let { runCatching { ctx.startActivity(it) } }
    }
    if (profile != null) ProfileCard(showCard, profile, name) { showCard = false }
    SubPanel(showThemes, "Select Theme", onClose = { showThemes = false }) { ThemeList(theme) { showThemes = false } }
    SubPanel(showDrops, "Dev Drops", "from the devs", border = true, onClose = { showDrops = false }) { DevDrops() }
    SubPanel(showFeedback, "Feedback", onClose = { showFeedback = false }) { Feedback(name) { showFeedback = false } }
    PrivacyProtocol(showPrivacy) { showPrivacy = false }
    CourseDetailsPage(showCourses) { showCourses = false }
    WhatsNew(showWhatsNew) { showWhatsNew = false }
    UpdateModal(showUpdate, onClose = { showUpdate = false })
}

private fun Modifier.drawBehindLine(color: Color) = this.drawBehind {
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
}

// ---------------------------------------------------------------- building blocks

@Composable
private fun BackButton(onClick: () -> Unit) {
    val c = R8.colors
    Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(0.9f) { Haptics.selection(); onClick() }, contentAlignment = Alignment.Center) {
        LucideIcon(Lucide.ChevronLeft, c.text, size = 24.dp, strokeWidth = 2.5f)
    }
}

@Composable
private fun PillButton(icon: com.ratiod.portalprobe.ui.icons.LucideIconData, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = R8.colors
    Row(
        modifier.clip(RoundedCornerShape(22.dp)).background(c.surface).tap { Haptics.selection(); onClick() }.padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        LucideIcon(icon, c.text, size = 16.dp)
        Txt(label, 14f, c.text, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = R8.colors
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Txt(title, 10f, c.muted, weight = FontWeight.Black, tracking = 0.25f, case = Case.Upper, softWrap = false)
            Box(Modifier.weight(1f).height(1.5.dp).clip(CircleShape).background(c.text.copy(alpha = 0.4f)))
        }
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
private fun SettingItem(
    icon: com.ratiod.portalprobe.ui.icons.LucideIconData?, label: String,
    toggle: Boolean = false, active: Boolean = false, value: String? = null, onClick: () -> Unit,
) {
    val c = R8.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tap { if (!toggle) Haptics.selection(); onClick() }.padding(horizontal = 8.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.alpha(0.8f)) { if (icon != null) LucideIcon(icon, c.text, size = 20.dp) else WhatsappGlyph(c.text, 20.dp) }
        Txt(label, 15f, c.text, Modifier.padding(start = 16.dp).weight(1f), weight = FontWeight.Medium, maxLines = 1)
        if (!value.isNullOrEmpty()) Txt(value, 14f, c.muted, Modifier.padding(horizontal = 8.dp).widthIn(max = 160.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (toggle) Toggle(active) else LucideIcon(Lucide.ChevronRight, c.muted, size = 20.dp, strokeWidth = 2.5f)
    }
}

@Composable
private fun Toggle(on: Boolean) {
    val c = R8.colors
    val track by animateColorAsState(if (on) c.highlight else Color(0xFF333333), tween(300), label = "track")
    val knob by animateColorAsState(if (on) c.bg else Color.White, tween(300), label = "knob")
    val x by animateDpAsState(if (on) 25.dp else 2.dp, tween(300), label = "x")
    Box(Modifier.size(48.dp, 28.dp).shadow(1.dp, CircleShape).clip(CircleShape).background(track)) {
        Box(Modifier.padding(start = x, top = 2.dp).size(21.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(knob))
    }
}

@Composable
private fun WhatsappGlyph(color: Color, size: androidx.compose.ui.unit.Dp) {
    val path = remember { androidx.compose.ui.graphics.vector.PathParser().parsePathString(WHATSAPP_PATH).toPath() }
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        drawScale(s, s, Offset.Zero) { drawPath(path, color) }
    }
}

@Composable
private fun ProfileEditor(name: String, onName: (String) -> Unit, seed: String, onRandom: () -> Unit, onApply: () -> Unit, onCancel: () -> Unit) {
    val c = R8.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(96.dp).clip(RoundedCornerShape(32.dp)).background(c.surface).border(2.dp, c.border, RoundedCornerShape(32.dp))) {
                UserAvatar(seed, Modifier.fillMaxSize().androidxScale(1.1f))
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(22.dp))
                    .pressTap(0.95f, onClick = onRandom).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                LucideIcon(Lucide.RefreshCw, c.text, size = 14.dp)
                Txt("randomize avatar", 10f, c.text, weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("display name", 10f, c.muted, Modifier.padding(start = 16.dp), tracking = 0.1f, case = Case.Upper)
            Field(name, onName, "New display name...", Modifier.focusRequester(focus), onDone = onApply, weight = FontWeight.Medium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.weight(2f).shadow(8.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(c.emphasis)
                    .pressTap(0.95f) { Haptics.medium(); onApply() }.padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                LucideIcon(Lucide.Check, c.bg, size = 16.dp, strokeWidth = 3f)
                Txt("apply", 12f, c.bg, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
            }
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(22.dp))
                    .pressTap(0.95f) { Haptics.selection(); onCancel() }.padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Txt("cancel", 12f, c.muted, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper) }
        }
    }
}

private fun Modifier.androidxScale(s: Float) = this.scale(s)

@Composable
private fun Field(
    value: String, onValue: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    minLines: Int = 1, radius: androidx.compose.ui.unit.Dp = 22.dp, onDone: (() -> Unit)? = null,
    weight: FontWeight = FontWeight.Normal,
) {
    val c = R8.colors
    val shape = RoundedCornerShape(radius)
    BasicTextField(
        value, onValue,
        modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.border, shape).padding(horizontal = 24.dp, vertical = 16.dp),
        textStyle = TextStyle(color = c.text, fontSize = 14.sp, fontFamily = com.ratiod.portalprobe.ui.theme.resolveFamily(com.ratiod.portalprobe.ui.theme.FontRole.Body), fontWeight = weight, lineHeight = 20.sp),
        cursorBrush = SolidColor(c.text),
        singleLine = minLines == 1, minLines = minLines,
        keyboardOptions = KeyboardOptions(imeAction = if (minLines == 1) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        decorationBox = { inner -> Box { if (value.isEmpty()) Txt(placeholder, 14f, com.ratiod.portalprobe.ui.common.PlaceholderGray, weight = weight); inner() } },
    )
}

@Composable
private fun ExactAlarmDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = R8.colors
    Dialog(onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(28.dp)).background(c.card).border(1.dp, c.border, RoundedCornerShape(28.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Txt("For class reminders to arrive at the 15 and 5 minute marks, allow Ratio'd to schedule exact alarms in Android settings?", 14f, c.text, leading = 1.5f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                Txt("not now", 12f, c.muted, Modifier.clip(RoundedCornerShape(16.dp)).tap(onClick = onDismiss).padding(12.dp), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
                Txt("open settings", 12f, c.bg, Modifier.clip(RoundedCornerShape(16.dp)).background(c.emphasis).tap(onClick = onConfirm).padding(12.dp), weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
            }
        }
    }
}

/** themePanelVariants: slides in from the right over a light backdrop. */
@Composable
private fun SubPanel(open: Boolean, title: String, subtitle: String? = null, border: Boolean = false, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = R8.colors
    AnimatedVisibility(open, enter = fadeIn(tween(500)), exit = fadeOut(tween(300))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)).tap(onClick = onClose))
    }
    AnimatedVisibility(open, enter = slideInHorizontally(tween(500, easing = PanelEase)) { it }, exit = slideOutHorizontally(tween(350, easing = EaseIn)) { it }) {
        val back = rememberPredictiveBack(open, onClose)
        Column(Modifier.fillMaxSize().backPreview(back).background(c.bg)) {
            Row(
                Modifier.fillMaxWidth().let { if (border) it.drawBehindBottom(c.border) else it }.safePadding(top = 48.dp, gap = 16.dp).padding(horizontal = 24.dp).padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BackButton(onClose)
                Column {
                    Txt(title, 20f, c.text, weight = FontWeight.Bold, tracking = -0.025f)
                    if (subtitle != null) Txt(subtitle, 10f, c.muted, role = FontRole.Mono)
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).safePadding(bottom = 24.dp, gap = 24.dp).padding(horizontal = 24.dp).padding(top = 24.dp), content = content)
        }
    }
}

private fun Modifier.drawBehindBottom(color: Color) = this.drawBehind {
    drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
}

// ---------------------------------------------------------------- theme picker

@Composable
private fun ColumnScope.ThemeList(current: String, onPicked: () -> Unit) {
    val c = R8.colors
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(parseTheme(current).colorTheme) }
    val defaults = listOf(ColorTheme.Default, ColorTheme.MinimalistDark, ColorTheme.Brutalist)
    fun pick(t: ThemeMeta) {
        Haptics.selection()
        selected = t.id
        val style = if (t.id == ColorTheme.Brutalist) UiStyle.Brutalist else UiStyle.Minimalist
        onPicked()
        // the sheet closes now and takes this composable's scope with it, so apply from the app scope
        AppState.setThemeLater(buildTheme(style, t.id), 400)
    }
    Column(Modifier.padding(bottom = 56.dp), verticalArrangement = Arrangement.spacedBy(40.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt("Default Presets", 11f, c.muted, Modifier.padding(horizontal = 4.dp), tracking = 0.2f, case = Case.Upper)
            COLOR_THEMES.filter { it.id in defaults }.forEach { t ->
                ThemeRow(t, selected == t.id, if (t.id != ColorTheme.Brutalist) "${t.name} (minimalist)" else t.name, stacked = false) { pick(t) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt("Named Collections (Minimalist)", 11f, c.muted, Modifier.padding(horizontal = 4.dp), tracking = 0.2f, case = Case.Upper)
            COLOR_THEMES.filter { it.id !in defaults && it.id != ColorTheme.Yam }.forEach { t ->
                ThemeRow(t, selected == t.id, t.name, stacked = true) { pick(t) }
            }
        }
    }
}

@Composable
private fun ThemeRow(t: ThemeMeta, active: Boolean, title: String, stacked: Boolean, onClick: () -> Unit) {
    val c = R8.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().clip(shape).background(if (active) c.highlight.copy(alpha = 0.1f) else c.surface)
            .border(1.5.dp, if (active) c.highlight else c.border, shape).pressTap(0.98f, onClick = onClick).padding(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                t.swatches.take(3).forEach { s -> Box(Modifier.size(24.dp).clip(CircleShape).background(s).border(1.dp, Color.Black.copy(alpha = 0.1f), CircleShape)) }
            }
            Column(Modifier.weight(1f)) {
                Txt(title, 15f, if (active) c.highlight else c.text, weight = FontWeight.Bold, leading = 1.25f)
                if (stacked) {
                    Txt(t.deity, 10f, c.muted, tracking = 0.1f, case = Case.Upper)
                    Txt(t.description, 11f, c.muted, leading = 1.25f)
                } else Txt("${t.deity}\n${t.description}", 11f, c.muted, Modifier.padding(top = 2.dp), leading = 1.375f)
            }
            Txt(if (t.isDark) "dark" else "light", 9f, Color.White.copy(alpha = 0.7f),
                Modifier.padding(top = 2.dp).clip(CircleShape).background(Color.Black.copy(alpha = if (t.isDark) 0.3f else 0.1f)).padding(horizontal = 8.dp, vertical = 2.dp),
                weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
        }
        if (active) Box(Modifier.align(Alignment.BottomEnd)) { LucideIcon(Lucide.Check, c.highlight, size = 18.dp, strokeWidth = 3f) }
    }
}

// ---------------------------------------------------------------- dev drops

@Composable
private fun DevDrops() {
    val c = R8.colors
    val uri = LocalUriHandler.current
    val items = remember { mutableStateListOf<JsonElement>() }
    LaunchedEffect(Unit) {
        runCatching { AppUpdater.getAnnouncements() }.getOrNull()?.let { d ->
            val history = d["history"].list
            items.clear()
            items.addAll(if (history.isNotEmpty()) history else if (d["id"].strOrNull != null) listOf(d) else emptyList())
        }
    }
    if (items.isEmpty()) {
        Column(Modifier.fillMaxWidth().height(256.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            LucideIcon(Lucide.Megaphone, c.muted, size = 32.dp, strokeWidth = 1.5f)
            Txt("no announcements yet", 14f, c.muted, weight = FontWeight.Medium)
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEach { item ->
            val shape = RoundedCornerShape(24.dp)
            Column(Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.border, shape).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item["text"].strOrNull?.let { Txt(it, 12f, c.text, weight = FontWeight.Medium, leading = 1.625f) }
                item["image_url"].strOrNull?.let { url ->
                    Box(Modifier.fillMaxWidth().heightIn(max = 256.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, c.border, RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center) {
                        AsyncImage(url, "Announcement", Modifier.fillMaxWidth().heightIn(max = 256.dp), contentScale = ContentScale.Fit)
                    }
                }
                val files = item["files"].list
                if (files.isNotEmpty()) Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    files.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.bg).border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .tap { f["url"].strOrNull?.takeIf { com.ratiod.portalprobe.ui.common.isSafeHttpsUrl(it) }?.let { runCatching { uri.openUri(it) } } }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LucideIcon(Lucide.Download, c.highlight, size = 14.dp)
                            Txt(f["name"].str ?: "file", 11f, c.text, Modifier.padding(start = 8.dp).weight(1f), role = FontRole.Mono, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            LucideIcon(Lucide.ExternalLink, c.muted, size = 14.dp)
                        }
                    }
                }
                item["created_at"].strOrNull?.let { raw ->
                    val shown = runCatching {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM, Locale("en", "IN")).format(Date.from(java.time.Instant.parse(raw)))
                    }.getOrDefault(raw)
                    Txt(shown, 9f, c.muted.copy(alpha = c.muted.alpha * 0.6f), Modifier.fillMaxWidth().padding(top = 4.dp), role = FontRole.Mono, align = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- feedback

@Composable
private fun Feedback(name: String, onSkip: () -> Unit) {
    val c = R8.colors
    val scope = rememberCoroutineScope()
    var rating by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("idle") }
    var count by remember { mutableIntStateOf(Storage.get("ratiod_feedback_count")?.toIntOrNull() ?: 0) }
    fun submit() {
        if (rating == 0 || status == "sending") return
        status = "sending"
        Haptics.medium()
        scope.launch {
            val ok = runCatching {
                NativeBackend.fetch("/feedback", buildJsonObject {
                    put("rating", kotlinx.serialization.json.JsonPrimitive(rating))
                    put("message", kotlinx.serialization.json.JsonPrimitive(message.trim().ifEmpty { "no message" }))
                    put("from", kotlinx.serialization.json.JsonPrimitive(name))
                }).ok
            }.getOrDefault(false)
            if (ok) { count++; Storage.set("ratiod_feedback_count", count.toString()); status = "sent"; Haptics.success() }
            else { status = "error"; Haptics.error() }
        }
    }
    when {
        count >= 5 -> Done("chill.", "stop spamming dawg.")
        status == "sent" -> Column {
            Done("dropped.", "we got it. thanks gng.")
            Txt("send another", 11f, c.text,
                Modifier.padding(top = 20.dp).clip(RoundedCornerShape(18.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(18.dp))
                    .tap { status = "idle"; rating = 0; message = "" }.padding(horizontal = 20.dp, vertical = 10.dp),
                weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
        }
        else -> Column(Modifier.widthIn(max = 384.dp), verticalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Txt("rating", 10f, c.muted, weight = FontWeight.Black, tracking = 0.25f, case = Case.Upper)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { s ->
                        val on = s <= rating
                        val col by animateColorAsState(if (on) c.highlight else c.border, tween(120), label = "star")
                        Box(Modifier.pressTap(0.95f) { Haptics.selection(); rating = s }.padding(4.dp)) {
                            LucideIcon(Lucide.Star, col, size = 32.dp, strokeWidth = 1.5f, fill = if (on) col else Color.Transparent)
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("message", 10f, c.muted, weight = FontWeight.Black, tracking = 0.25f, case = Case.Upper)
                Field(message, { message = it }, "show some love or roast us", minLines = 5)
                Txt("we'll grab your name with this", 10f, c.muted.copy(alpha = c.muted.alpha * 0.6f), Modifier.padding(horizontal = 4.dp))
            }
            if (status == "error") Txt("something went cooked. try again.", 12f, c.secondary)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val enabled = rating > 0 && status != "sending"
                Box(
                    Modifier.weight(2f).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(22.dp)).background(c.emphasis)
                        .pressTap(0.95f, enabled = enabled, onClick = ::submit).padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(if (status == "sending") "dropping..." else "drop it", 12f, c.bg, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper) }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(22.dp))
                        .pressTap(0.95f, onClick = onSkip).padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt("skip", 12f, c.muted, weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper) }
            }
        }
    }
}

@Composable
private fun Done(title: String, sub: String) {
    val c = R8.colors
    Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt(title, 48f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Lower)
        Txt(sub, 13f, c.muted)
    }
}

// ---------------------------------------------------------------- profile card

@Composable
private fun ProfileCard(open: Boolean, profile: JsonObject, name: String, onClose: () -> Unit) {
    val c = R8.colors
    AnimatedVisibility(open, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.9f)) {
        val back = rememberPredictiveBack(open, onClose)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).tap(onClick = onClose).padding(24.dp), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(32.dp)
            Column(Modifier.backPreview(back).widthIn(max = 384.dp).fillMaxWidth().aspectRatio(3f / 4.5f).shadow(24.dp, shape).clip(shape).background(c.bg).border(1.dp, c.border, shape).tap { }) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    Canvas(Modifier.fillMaxSize().alpha(0.9f)) {
                        val sx = size.width / 500f; val sy = size.height / 500f
                        val p = Path().apply {
                            moveTo(0f, 0f); lineTo(500f * sx, 0f); lineTo(500f * sx, 320f * sy)
                            cubicTo(420f * sx, 320f * sy, 380f * sx, 180f * sy, 250f * sx, 180f * sy)
                            cubicTo(120f * sx, 180f * sy, 80f * sx, 320f * sy, 0f, 320f * sy); close()
                        }
                        drawPath(p, Brush.linearGradient(listOf(c.highlight, c.secondary), Offset.Zero, Offset(size.width, size.height)))
                        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.2f), Color.Transparent), Offset(size.width, 0f), size.maxDimension * 0.7f))
                    }
                    Box(Modifier.align(Alignment.TopEnd).padding(24.dp).size(40.dp).clip(CircleShape).background(c.text.copy(alpha = 0.05f)).tap(onClick = onClose),
                        contentAlignment = Alignment.Center) { LucideIcon(Lucide.X, c.text.copy(alpha = 0.4f), size = 20.dp) }
                }
                Column(Modifier.weight(1f).padding(horizontal = 32.dp)) {
                    Txt(name.lowercase(), 36f, c.text, Modifier.padding(top = 16.dp, bottom = 4.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.9f)
                    Txt("${profile["dept"].strOrNull ?: profile["program"].strOrNull ?: ""} student", 11f, c.text.copy(alpha = 0.3f), weight = FontWeight.Bold, tracking = 0.15f, leading = 1.25f, case = Case.Upper)
                    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        val batch = profile["batch"].strOrNull
                        CardStat("batch", if (batch == "1/2") "2" else batch ?: "N/A", Modifier.weight(1f))
                        CardStat("semester", profile["semester"].strOrNull ?: "N/A", Modifier.weight(1f))
                        CardStat("section", profile["section"].strOrNull?.replace(Regex("[()]"), "") ?: "N/A", Modifier.weight(1f))
                    }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth().padding(bottom = 32.dp), verticalAlignment = Alignment.Bottom) {
                        Row(Modifier.height(28.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, c.border, RoundedCornerShape(8.dp)), verticalAlignment = Alignment.CenterVertically) {
                            Txt("SRMIST", 9f, c.text.copy(alpha = 0.5f), Modifier.padding(horizontal = 8.dp), weight = FontWeight.Black)
                            Box(Modifier.width(1.dp).fillMaxHeight().background(c.border))
                            Box(Modifier.fillMaxHeight().background(c.text.copy(alpha = 0.03f)).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    repeat(3) { Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(3) { Box(Modifier.size(2.dp).clip(CircleShape).background(c.text.copy(alpha = 0.2f))) } } }
                                }
                            }
                            Box(Modifier.width(1.dp).fillMaxHeight().background(c.border))
                            Txt(profile["regNo"].str ?: "", 9f, c.text.copy(alpha = 0.5f), Modifier.padding(horizontal = 8.dp), weight = FontWeight.Bold, tracking = -0.025f)
                        }
                        Spacer(Modifier.weight(1f))
                        Txt("ratio'd", 14f, c.text, weight = FontWeight.Black, role = FontRole.Urbanosta, tracking = -0.025f, case = Case.Lower)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardStat(label: String, value: String, modifier: Modifier) {
    val c = R8.colors
    Column(modifier) {
        Txt(label, 8f, c.text.copy(alpha = 0.3f), Modifier.padding(bottom = 2.dp), weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
        Txt(value, 13f, c.text.copy(alpha = 0.8f), weight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- app updates

/** shared/NativeUpdateModal.tsx. [initial] is an update the launch check already found (and maybe staged). */
@Composable
fun UpdateModal(open: Boolean, onClose: () -> Unit, initial: Pair<UpdateInfo, Boolean>? = null) {
    val c = R8.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var downloaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val progress by AppUpdater.progress.collectAsState()

    fun download(i: UpdateInfo) {
        if (i.apkUrl == null) return
        downloading = true; error = null
        scope.launch {
            runCatching { AppUpdater.downloadUpdate(i) }
                .onSuccess { downloaded = true; status = "Update downloaded. Install when you’re ready." }
                .onFailure { error = it.message ?: "Update download failed." }
            downloading = false
        }
    }
    fun check() {
        checking = true; error = null; status = null; info = null
        scope.launch {
            runCatching { AppUpdater.checkUpdate() }.onSuccess { r ->
                info = r
                when {
                    r.checkFailed -> error = r.message ?: "GitHub releases are not publicly accessible to this app."
                    !r.updateAvailable -> status = r.message ?: "Installed v${r.currentVersion.removePrefix("v")}. Latest published release: ${r.tagName.ifEmpty { r.currentVersion }}."
                    else -> if (AppUpdater.isStaged(r.tagName)) downloaded = true else download(r)
                }
            }.onFailure { error = it.message ?: "Failed to check GitHub releases." }
            checking = false
        }
    }
    fun install() {
        if (!AppUpdater.canRequestPackageInstalls()) {
            AppUpdater.openInstallPermissionSettings(ctx)
            status = "Allow Ratio'd to install apps in Android settings, return here, then tap Install again."
            return
        }
        error = null
        runCatching { AppUpdater.installDownloadedUpdate(ctx) }
            .onSuccess { status = "Installer launched. Please confirm the update on your device." }
            .onFailure { error = it.message ?: "Could not open Android installer." }
    }
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        downloaded = false
        if (initial != null) {
            info = initial.first; downloaded = initial.second; error = null; status = if (initial.second) "Update downloaded. Install when you’re ready." else null
            if (!initial.second) download(initial.first)
        } else check()
    }

    if (!open) return
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.72f)).tap(onClick = onClose).padding(16.dp), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(28.dp)
            Column(Modifier.widthIn(max = 448.dp).fillMaxWidth().shadow(24.dp, shape).clip(shape).background(c.card).border(1.dp, c.border, shape).tap { }.padding(24.dp)) {
                Box(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(end = 32.dp, bottom = 20.dp)) {
                        Txt("Ratio'd Android", 9f, c.muted, weight = FontWeight.Bold, tracking = 0.3f, case = Case.Upper)
                        Txt("app updates", 24f, c.text, Modifier.padding(top = 4.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.025f, case = Case.Lower)
                        Txt("Current version ${info?.currentVersion ?: AppUpdater.currentVersion}", 12f, c.muted, Modifier.padding(top = 4.dp))
                    }
                    Box(Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(8.dp)).tap(onClick = onClose).padding(4.dp)) { LucideIcon(Lucide.X, c.muted, size = 20.dp) }
                }
                val i = info
                when {
                    checking -> Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val spin = rememberSpin()
                        Box(Modifier.androidxRotate(spin.value)) { LucideIcon(Lucide.RefreshCw, c.highlight, size = 24.dp) }
                        Txt("Checking for updates...", 14f, c.muted)
                    }
                    i != null && i.updateAvailable -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(16.dp)) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Txt("New Version", 9f, c.highlight, Modifier.weight(1f), weight = FontWeight.Bold, tracking = 0.25f, case = Case.Upper)
                                Txt(i.tagName, 12f, c.text, Modifier.clip(CircleShape).background(c.card).border(1.dp, c.border, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), role = FontRole.Mono)
                            }
                            Txt(i.releaseName.ifEmpty { "Update Available" }, 14f, c.text, weight = FontWeight.SemiBold)
                            if (i.changelog.isNotBlank()) Txt(i.changelog.trim(), 12f, c.muted,
                                Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.bg).padding(12.dp),
                                role = FontRole.Mono, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        }
                        if (downloading) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val pct = progress.coerceIn(0, 100)
                            Row(Modifier.fillMaxWidth()) {
                                Txt("Downloading APK...", 12f, c.muted, Modifier.weight(1f))
                                Txt("$pct%", 12f, c.muted)
                            }
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.surface)) {
                                val w by animateFloatAsStateCompat(pct / 100f)
                                Box(Modifier.fillMaxWidth(w).fillMaxHeight().clip(CircleShape).background(c.highlight))
                            }
                        } else Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.highlight)
                                .pressTap(0.98f) { Haptics.medium(); if (downloaded) install() else download(i) }.padding(vertical = 12.dp, horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LucideIcon(Lucide.Download, c.text, size = 16.dp)
                            Txt(if (downloaded) "Install Update" else "Download Update", 12f, c.text, weight = FontWeight.Bold, tracking = 0.05f, case = Case.Upper)
                        }
                        status?.let { Txt(it, 12f, c.muted) }
                    }
                    else -> Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (error != null) LucideIcon(Lucide.AlertCircle, c.secondary, size = 30.dp) else LucideIcon(Lucide.CheckCircle2, c.highlight, size = 30.dp)
                        Txt(status ?: "You are currently running the latest version.", 14f, c.text, align = androidx.compose.ui.text.style.TextAlign.Center)
                        Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).tap { Haptics.selection(); check() }.padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LucideIcon(Lucide.RefreshCw, c.highlight, size = 12.dp)
                            Txt("Check again", 12f, c.highlight)
                        }
                    }
                }
                error?.let { e ->
                    Row(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.secondary, RoundedCornerShape(12.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LucideIcon(Lucide.AlertCircle, c.secondary, size = 16.dp)
                        Txt(e, 12f, c.secondary)
                    }
                }
            }
        }
    }
}

private fun Modifier.androidxRotate(deg: Float) = this.rotate(deg)

@Composable
private fun animateFloatAsStateCompat(target: Float) =
    androidx.compose.animation.core.animateFloatAsState(target, tween(200, easing = com.ratiod.portalprobe.ui.common.EaseOut), label = "progress")

private const val WHATSAPP_PATH = "M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A14.142 14.142 0 0012 0C5.383 0 0 5.383 0 12c0 2.112.551 4.17 1.595 5.987L0 24l6.155-1.614A11.954 11.954 0 0012 24c6.617 0 12-5.383 12-12 0-3.204-1.248-6.216-3.514-8.482z"
