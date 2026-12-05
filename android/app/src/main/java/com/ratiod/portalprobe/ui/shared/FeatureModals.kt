package com.ratiod.portalprobe.ui.shared

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.NativeBackend
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.jsonOf
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.data.truthy
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.backPreview
import com.ratiod.portalprobe.ui.common.blockTouches
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.rememberPredictiveBack
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.theme.COLOR_THEMES
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.ColorTheme
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.ThemeMeta
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.UiStyle
import com.ratiod.portalprobe.ui.theme.buildTheme
import com.ratiod.portalprobe.ui.theme.parseTheme
import com.ratiod.portalprobe.ui.theme.rememberTxtStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val OutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** window "ratiod:theme-feature-dismissed": lets the portal feature modal queue behind the theme one. */
private val themeFeatureDismissed = MutableStateFlow(false)

@Composable
private fun Modifier.backdropBlur(haze: HazeState, radius: Dp): Modifier {
    val style = remember(radius) { HazeBlurStyle { blurRadius(radius); backgroundColor(Color.Transparent); noiseFactor(0f) } }
    return this.hazeBlur(HazeInput.Sources(haze), style)
}

// ---------------------------------------------------------------- ThemeFeatureModal.tsx

@Composable
fun ThemeFeatureModal(haze: HazeState) {
    var open by remember { mutableStateOf(false) }
    var transitioning by remember { mutableStateOf(false) }
    val theme by AppState.theme.collectAsState()
    val active = parseTheme(theme).colorTheme
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        if (Storage.get("ratiod_seen_theme_feature_v9") != null) return@LaunchedEffect
        delay(1000); open = true
    }
    val close = {
        open = false
        Storage.set("ratiod_seen_theme_feature_v9", "true")
        themeFeatureDismissed.value = true
    }
    fun select(id: ColorTheme) {
        if (active == id) return
        Haptics.selection()
        transitioning = true
        AppState.setTheme(buildTheme(UiStyle.Minimalist, id))
        scope.launch { delay(320); transitioning = false }
    }
    val defaults = remember { COLOR_THEMES.filter { it.id == ColorTheme.MinimalistDark || it.id == ColorTheme.Default } }
    val collections = remember { COLOR_THEMES.filter { it.id !in setOf(ColorTheme.MinimalistDark, ColorTheme.Default, ColorTheme.Brutalist) } }

    val back = rememberPredictiveBack(open, close)
    AnimatedVisibility(open, enter = fadeIn(tween(300)), exit = fadeOut(tween(300))) {
        Box(Modifier.fillMaxSize().backdropBlur(haze, 4.dp).background(Color.Black.copy(alpha = 0.75f)).tap(onClick = close))
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val maxH = maxHeight * 0.85f
        AnimatedVisibility(
            open,
            enter = slideInVertically(framerSpring(28f, 300f)) { it } + fadeIn(framerSpring(28f, 300f), 0.5f),
            exit = slideOutVertically(framerSpring(28f, 300f)) { it } + fadeOut(framerSpring(28f, 300f)),
        ) {
            val c = R8.colors
            val drag = remember { Animatable(0f) }
            val density = LocalDensity.current.density
            val shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxH).backPreview(back)
                    .graphicsLayer { translationY = drag.value }
                    .shadow(24.dp, shape).clip(shape).background(c.bg).topLine(c.border).blockTouches(),
            ) {
                // only the handle starts the drag (dragListener={false}); elastic .5 downwards
                Box(
                    Modifier.fillMaxWidth().pointerInput(Unit) {
                        var vel = 0f
                        detectVerticalDragGestures(onDragEnd = {
                            if (drag.value > 100f * density || vel > 400f * density) close()
                            else scope.launch { drag.animateTo(0f, framerSpring(28f, 300f)) }
                        }) { ch, dy -> ch.consume(); vel = dy * 60f; scope.launch { drag.snapTo((drag.value + dy * 0.5f).coerceAtLeast(0f)) } }
                    }.padding(top = 12.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.width(48.dp).height(6.dp).clip(CircleShape).background(c.text10)) }

                val blurR by animateDpAsState(if (transitioning) 8.dp else 0.dp, tween(320, easing = OutExpo), label = "tblur")
                val fade by animateFloatAsState(if (transitioning) 0.75f else 1f, tween(320, easing = OutExpo), label = "tfade")
                Column(Modifier.weight(1f, fill = false).blur(blurR).alpha(fade)) {
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Txt("themes", 30f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f, case = Case.Lower)
                            Txt("choose a palette. you can also switch anytime in your profile.", 13f, c.muted, Modifier.padding(top = 6.dp), weight = FontWeight.Medium, leading = 1.25f)
                        }
                        Box(Modifier.padding(top = 2.dp).size(36.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).pressTap(0.9f) { Haptics.light(); close() },
                            contentAlignment = Alignment.Center) { LucideIcon(Lucide.X, c.muted, size = 18.dp, strokeWidth = 2.5f) }
                    }
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        ThemeGroup("defaults", defaults, active, ::select)
                        Box(Modifier.padding(bottom = 24.dp)) { ThemeGroup("collections", collections, active, ::select) }
                    }
                }
                // bg-theme-bg/80 isn't generated: the footer is a blurred strip over the list
                Box(Modifier.fillMaxWidth().topLine(c.border).padding(16.dp)) {
                    Txt(
                        "done", 13f, c.bg,
                        Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(c.highlight)
                            .pressTap(0.98f) { Haptics.light(); close() }.padding(vertical = 16.dp),
                        weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper, align = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeGroup(label: String, themes: List<ThemeMeta>, active: ColorTheme, onSelect: (ColorTheme) -> Unit) {
    val c = R8.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt(label, 10f, c.muted, Modifier.padding(horizontal = 4.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { themes.forEach { ThemeRow(it, it.id == active, onSelect) } }
    }
}

@Composable
private fun ThemeRow(t: ThemeMeta, isActive: Boolean, onSelect: (ColorTheme) -> Unit) {
    val c = R8.colors
    val shape = RoundedCornerShape(22.dp)
    val name = when (t.id) { ColorTheme.Default -> "minimalist light"; ColorTheme.MinimalistDark -> "minimalist dark"; else -> t.name.lowercase() }
    // bg-theme-highlight/10 and bg-theme-surface/70 aren't generated: only the 2px border changes
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(shape).border(2.dp, if (isActive) c.highlight else c.border, shape)
            .pressTap(0.98f) { onSelect(t.id) }.padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(name, 16f, if (isActive) c.highlight else c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.025f, leading = 1.25f, case = Case.Lower)
                if (isActive) Box(Modifier.size(16.dp).clip(CircleShape).background(c.highlight), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.Check, c.bg, size = 10.dp, strokeWidth = 3f)
                }
            }
            val sub = t.deity.lowercase() + if (t.description.isNotEmpty()) " • ${t.description.lowercase()}" else ""
            Txt(sub, 12f, c.muted, weight = FontWeight.Medium, leading = 1.375f, case = Case.Lower)
        }
        Row(
            Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.2f)).border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            t.swatches.forEach { s -> Box(Modifier.size(16.dp).shadow(1.dp, CircleShape).clip(CircleShape).background(s).border(1.dp, Color.Black.copy(alpha = 0.2f), CircleShape)) }
        }
    }
}

/** border-t only. */
private fun Modifier.topLine(color: Color): Modifier = this.drawWithContent {
    drawContent()
    drawLine(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx())
}

// ---------------------------------------------------------------- PortalFeatureModal.tsx

@Composable
fun PortalFeatureModal(haze: HazeState) {
    val data by AppState.userData.collectAsState()
    val isPortal = data?.get("isPortal").truthy
    var open by remember { mutableStateOf(false) }
    val dismissedTheme by themeFeatureDismissed.collectAsState()
    LaunchedEffect(isPortal, dismissedTheme) {
        if (isPortal) { Storage.set("ratiod_seen_portal_feature_v1", "true"); return@LaunchedEffect }
        if (Storage.get("ratiod_seen_portal_feature_v1") != null) return@LaunchedEffect
        when {
            dismissedTheme -> { delay(500); open = true }
            Storage.get("ratiod_seen_theme_feature_v9") != null -> { delay(1200); open = true }
        }
    }
    if (isPortal) return
    val close = { open = false; Storage.set("ratiod_seen_portal_feature_v1", "true") }
    val back = rememberPredictiveBack(open, close)
    val c = R8.colors
    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().backdropBlur(haze, 12.dp).background(Color.Black.copy(alpha = 0.7f)).tap(onClick = close))
    }
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            open,
            enter = fadeIn(framerSpring(25f, 300f)) + scaleIn(framerSpring(25f, 300f), 0.95f) + slideInVertically(framerSpring(25f, 300f)) { 60 },
            exit = fadeOut(framerSpring(25f, 300f)) + scaleOut(framerSpring(25f, 300f), 0.95f) + slideOutVertically(framerSpring(25f, 300f)) { 60 },
        ) {
            val shape = RoundedCornerShape(32.dp)
            Column(Modifier.widthIn(max = 384.dp).fillMaxWidth().backPreview(back).shadow(24.dp, shape).clip(shape).background(c.bg).border(1.dp, c.border, shape).blockTouches()) {
                // the from-theme-highlight/20 gradient isn't generated: a plain surface header
                Box(Modifier.fillMaxWidth().height(128.dp).background(c.surface).bottomLine(c.border), contentAlignment = Alignment.Center) {
                    val a = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { delay(150); a.animateTo(1f, framerSpring(10f, 100f)) }
                    Box(
                        Modifier.graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1f - a.value) * 10f * density }
                            .size(64.dp).shadow(20.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(c.bg).border(1.dp, c.border, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) { LucideIcon(Lucide.ShieldCheck, c.highlight, size = 32.dp) }
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(16.dp).clip(CircleShape).backdropBlur(haze, 12.dp).tap { Haptics.light(); close() }.padding(8.dp),
                    ) { LucideIcon(Lucide.X, c.muted, size = 16.dp) }
                }
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt("student portal", 24f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, case = Case.Lower)
                        Txt("backup attendance source", 10f, c.highlight, Modifier.padding(top = 4.dp), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.3f, case = Case.Upper)
                    }
                    Txt(
                        "academia servers acting up? you can now sign in directly via student portal to fetch your latest attendance numbers.",
                        14f, c.muted, weight = FontWeight.Bold, leading = 1.625f, align = TextAlign.Center,
                    )
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(c.highlight)
                                .pressTap { Haptics.medium(); close(); AppState.portalAuthOpen.value = true }.padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Txt("sign in via portal", 12f, c.bg, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                            LucideIcon(Lucide.ArrowRight, c.bg, size = 16.dp)
                        }
                        Txt(
                            "maybe later", 12f, c.muted,
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).tap { Haptics.light(); close() }.padding(vertical = 10.dp),
                            weight = FontWeight.Bold, case = Case.Lower, align = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.bottomLine(color: Color): Modifier = this.drawWithContent {
    drawContent()
    drawLine(color, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx())
}

// ---------------------------------------------------------------- PortalLoginModal.tsx

private val PORTAL_MESSAGES = listOf(
    "academia's being dramatic, logging into the portal instead",
    "student portal has the real answers, hold on",
    "portal > academia, obviously",
    "bypassing the dino, going straight to the source",
    "academia down? second entry unlocked.",
)

private val ErrorRed = Color(0xFFFF4D4D)
private val Yellow500 = Color(0xFFEAB308)
/** placeholder:text-theme-muted/40 isn't generated: the browser's default placeholder grey. */

@Composable
fun PortalLoginModal(haze: HazeState) {
    val open by AppState.portalAuthOpen.collectAsState()
    val mode by AppState.portalAuthMode.collectAsState()
    val captchaOnly = mode == "captcha_only"
    val onClose = { AppState.portalAuthOpen.value = false }
    val scope = rememberCoroutineScope()

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var captcha by remember { mutableStateOf("") }
    var captchaImage by remember { mutableStateOf<String?>(null) }
    var cdigest by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadingCaptcha by remember { mutableStateOf(false) }
    var loadingOcr by remember { mutableStateOf(false) }
    var ocrStatus by remember { mutableStateOf<String?>(null) }
    var ocrExhausted by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    suspend fun fetchCaptcha(clearError: Boolean = true) {
        loadingCaptcha = true
        if (clearError) error = ""
        ocrStatus = null
        try {
            val res = NativeBackend.fetch("/portal/captcha")
            if (!res.ok) { error = res.body["detail"].strOrNull ?: "couldn't fetch captcha"; return }
            captchaImage = res.body["captcha_image"].strOrNull ?: res.body["image"].strOrNull
            cdigest = res.body["session"].strOrNull ?: res.body["cdigest"].strOrNull
            captcha = ""
        } catch (e: Exception) {
            error = e.message ?: "portal unreachable right now"
        } finally { loadingCaptcha = false }
    }

    suspend fun submit(captchaVal: String, overrideDigest: String? = null, useOcr: Boolean = false): Boolean {
        val digest = overrideDigest ?: cdigest
        if (username.isEmpty() || password.isEmpty() || digest == null) return false
        loading = true; error = ""
        try {
            val body = buildMap<String, Any?> {
                put("username", username); put("password", password)
                if (!useOcr) put("captcha", captchaVal)
                put("cdigest", digest)
            }
            val res = NativeBackend.fetch("/portal/login", jsonOf(*body.toList().toTypedArray()))
            val data = res.body.obj ?: JsonObject(emptyMap())
            if (!res.ok) {
                val detail = data["detail"]
                val dObj = detail as? JsonObject
                val type = dObj?.get("type").str ?: ""
                val msg = dObj?.get("message").strOrNull ?: detail.strOrNull ?: ""
                val dl = detail.strOrNull?.lowercase()
                ocrExhausted = true
                error = when {
                    type == "ACCOUNT_LOCKED" || dl?.contains("locked") == true -> msg.ifEmpty { "Your Student Portal account is locked due to too many failed attempts." }
                    type == "INVALID_CREDENTIALS" || dl?.contains("credentials") == true -> {
                        password = ""
                        msg.ifEmpty { "Invalid login credentials. Make sure this is your Student Portal password and not your Academia password!" }
                    }
                    type == "WRONG_CAPTCHA" || dl?.contains("captcha") == true -> msg.ifEmpty { "Invalid captcha. Please enter the new one." }
                    else -> msg.ifEmpty { "Authentication failed." }
                }
                val img = dObj?.get("captcha_image").strOrNull ?: dObj?.get("image").strOrNull
                val dg = dObj?.get("cdigest").strOrNull
                if (img != null && dg != null) { captchaImage = img; cdigest = dg; captcha = "" } else fetchCaptcha(false)
                return false
            }
            data["cookies"]?.let {
                Storage.saveEncrypted("portal_cookies", it)
                Storage.saveEncrypted("portal_credentials", jsonOf("username" to username, "password" to password))
            }
            val att = data["attendance"].list; val monthly = data["monthly"].list; val marks = data["marks"].list
            if (att.isNotEmpty() || monthly.isNotEmpty() || marks.isNotEmpty()) {
                val next = LinkedHashMap<String, JsonElement>(AppState.userData.value ?: emptyMap())
                if (att.isNotEmpty()) next["attendance"] = data["attendance"]!!
                if (monthly.isNotEmpty()) next["monthly"] = data["monthly"]!!
                if (marks.isNotEmpty()) next["marks"] = data["marks"]!!
                next["isPortal"] = JsonPrimitive(true)
                val obj = JsonObject(next)
                AppState.userData.value = obj
                Storage.setJson("ratio_data", obj)
            }
            Haptics.success()
            onClose()
            return true
        } catch (e: Exception) {
            error = e.message ?: "something broke, try again"
            fetchCaptcha(false)
            return false
        } finally { loading = false }
    }

    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        error = ""; captcha = ""; password = ""; ocrStatus = null; ocrExhausted = false
        val portal = Storage.loadDecrypted("portal_credentials")
        val acad = Storage.loadDecrypted("ratio_credentials")
        val strip = Regex("@srmist\\.edu\\.in$", RegexOption.IGNORE_CASE)
        val pu = portal["username"].strOrNull
        if (!pu.isNullOrEmpty()) {
            username = pu.replace(strip, "")
            portal["password"].strOrNull?.takeIf { it.isNotEmpty() }?.let { password = it }
        } else acad["username"].strOrNull?.takeIf { it.isNotEmpty() }?.let { username = it.replace(strip, "") }
        fetchCaptcha(false)
    }
    // the web picks one of these on open but never renders it
    remember(open) { PORTAL_MESSAGES.random() }

    val isCaptchaView = captchaOnly && username.isNotEmpty() && password.isNotEmpty() && !ocrExhausted
    val showCaptcha = isCaptchaView || ocrExhausted
    val c = R8.colors
    val back = rememberPredictiveBack(open, onClose)

    AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().backdropBlur(haze, 24.dp).background(Color.Black.copy(alpha = 0.8f)).tap(onClick = onClose))
    }
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            open,
            enter = fadeIn(tween(250, easing = OutExpo)) + scaleIn(tween(250, easing = OutExpo), 0.94f) + slideInVertically(tween(250, easing = OutExpo)) { 60 },
            exit = fadeOut(tween(250, easing = OutExpo)) + scaleOut(tween(250, easing = OutExpo), 0.94f) + slideOutVertically(tween(250, easing = OutExpo)) { 60 },
        ) {
            val shape = RoundedCornerShape(32.dp)
            Box(Modifier.widthIn(max = 448.dp).fillMaxWidth().backPreview(back).shadow(24.dp, shape).clip(shape).background(c.card).border(1.dp, c.border, shape).blockTouches()) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                    Column(Modifier.padding(top = 4.dp, bottom = 24.dp, end = 44.dp)) {
                        Txt("student portal", 20f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.025f, case = Case.Lower)
                        Txt(if (isCaptchaView) "session expired • enter captcha" else "backup source authentication", 9f, c.muted, Modifier.padding(top = 2.dp),
                            weight = FontWeight.Bold, tracking = 0.3f, case = Case.Upper)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (!isCaptchaView) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FieldLabel("NetID / Register No")
                                PortalField(username, { username = it }, "ab1234 or RA211100...")
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FieldLabel("password (student portal)")
                                Box(contentAlignment = Alignment.CenterEnd) {
                                    PortalField(password, { password = it }, "••••••••", password = !showPassword, endPad = 44.dp)
                                    Box(Modifier.padding(end = 14.dp).tap { showPassword = !showPassword }.padding(4.dp)) {
                                        LucideIcon(if (showPassword) Lucide.EyeOff else Lucide.Eye, c.muted, size = 16.dp)
                                    }
                                }
                                Txt("enter student portal pw (not academia)", 12f, Yellow500.copy(alpha = 0.9f), Modifier.padding(start = 4.dp, top = 4.dp), weight = FontWeight.Medium)
                            }
                        } else {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(Modifier.weight(1f)) {
                                    Txt("user: ", 12f, c.muted, role = FontRole.Mono)
                                    Txt(username, 12f, c.text, weight = FontWeight.Bold, role = FontRole.Mono)
                                }
                                Txt("creds saved", 9f, c.text,
                                    Modifier.clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).padding(horizontal = 10.dp, vertical = 2.dp),
                                    weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                            }
                        }

                        if (showCaptcha) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { FieldLabel("captcha verification", indent = false) }
                                ocrStatus?.let { Txt(it, 9f, c.highlight, role = FontRole.Mono) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    PortalField(captcha, { if (it.length <= 8) captcha = it }, "type captcha", mono = true, height = 52.dp)
                                }
                                Box(
                                    Modifier.width(125.dp).height(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, c.border, RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when {
                                        loadingCaptcha -> { val s = rememberSpin(); Box(Modifier.rotate(s.value)) { LucideIcon(Lucide.Loader2, Color(0xFF737373), size = 16.dp) } }
                                        captchaImage != null -> DataImage(captchaImage!!, Modifier.fillMaxSize().padding(4.dp))
                                        else -> Txt("loading", 8f, Color(0xFFA3A3A3), weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                                    }
                                }
                                Box(
                                    Modifier.width(40.dp).height(52.dp).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp))
                                        .pressTap { Haptics.light(); scope.launch { fetchCaptcha(false) } },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val s = rememberSpin(running = loadingCaptcha)
                                    Box(Modifier.rotate(if (loadingCaptcha) s.value else 0f)) { LucideIcon(Lucide.RefreshCw, c.muted, size = 14.dp) }
                                }
                                val ocrDisabled = loadingCaptcha || loadingOcr || captchaImage == null
                                Box(
                                    Modifier.height(52.dp).alpha(if (ocrDisabled) 0.4f else 1f).clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(16.dp))
                                        .pressTap(enabled = !ocrDisabled) {
                                            Haptics.light()
                                            val dg = cdigest ?: return@pressTap
                                            scope.launch {
                                                loadingOcr = true; ocrStatus = "trying on-device OCR login..."
                                                try { if (!submit("", dg, useOcr = true)) ocrStatus = "enter CAPTCHA manually" }
                                                catch (e: Exception) { ocrStatus = "ocr login failed"; error = e.message ?: "On-device OCR login failed" }
                                                finally { loadingOcr = false }
                                            }
                                        }.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // the "ocr login" label is sm:inline: hidden on phones, so just the icon
                                    if (loadingOcr) { val s = rememberSpin(); Box(Modifier.rotate(s.value)) { LucideIcon(Lucide.Loader2, c.highlight, size = 13.dp) } }
                                    else LucideIcon(Lucide.Zap, c.highlight, size = 13.dp)
                                }
                            }
                        }

                        AnimatedVisibility(error.isNotEmpty(), enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut()) {
                            Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                LucideIcon(Lucide.AlertCircle, ErrorRed, size = 14.dp)
                                Txt(error, 11f, ErrorRed, weight = FontWeight.Bold, case = Case.Lower)
                            }
                        }

                        val disabled = loading || loadingCaptcha || username.isEmpty() || password.isEmpty() || (showCaptcha && captcha.isEmpty())
                        Row(
                            Modifier.padding(top = 8.dp).fillMaxWidth().alpha(if (disabled) 0.3f else 1f)
                                .shadow(16.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(c.highlight)
                                .pressTap(0.98f, enabled = !disabled) { Haptics.medium(); scope.launch { submit(captcha) } }.padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (loading) { val s = rememberSpin(); Box(Modifier.rotate(s.value)) { LucideIcon(Lucide.Loader2, Color.Black, size = 16.dp) } }
                            Txt(if (loading) "verifying..." else "login to portal", 12f, Color.Black, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(24.dp).size(36.dp).clip(CircleShape).border(1.dp, c.border, CircleShape).pressTap { Haptics.light(); onClose() },
                    contentAlignment = Alignment.Center,
                ) { LucideIcon(Lucide.X, c.muted, size = 16.dp) }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String, indent: Boolean = true) =
    Txt(text, 9f, R8.colors.muted, if (indent) Modifier.padding(start = 4.dp) else Modifier, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.3f, case = Case.Upper)

@Composable
private fun PortalField(
    value: String, onChange: (String) -> Unit, placeholder: String,
    password: Boolean = false, mono: Boolean = false, endPad: Dp = 16.dp, height: Dp? = null,
) {
    val c = R8.colors
    var focused by remember { mutableStateOf(false) }
    val style = rememberTxtStyle(14f, c.text, FontWeight.Normal, FontRole.Body, if (mono) 0.1f else 0f)
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().let { if (height != null) it.height(height) else it }
            .clip(shape).background(c.surface).border(1.dp, if (focused) c.text else c.border, shape)
            .onFocusChanged { focused = it.isFocused }
            .padding(start = if (mono) 14.dp else 16.dp, end = endPad, top = 14.dp, bottom = 14.dp),
        textStyle = style, singleLine = true, cursorBrush = SolidColor(c.text),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Text, autoCorrectEnabled = false),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Txt(placeholder, 14f, com.ratiod.portalprobe.ui.common.PlaceholderGray, role = if (mono) FontRole.Sans else FontRole.Body)
                inner()
            }
        },
    )
}

@Composable
private fun DataImage(dataUrl: String, modifier: Modifier) {
    val bmp = remember(dataUrl) {
        runCatching {
            val bytes = Base64.decode(dataUrl.substringAfter("base64,", dataUrl), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    if (bmp != null) Image(bmp, "captcha", modifier, contentScale = ContentScale.Fit)
}
