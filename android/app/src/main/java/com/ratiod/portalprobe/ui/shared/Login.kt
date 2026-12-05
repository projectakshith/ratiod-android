package com.ratiod.portalprobe.ui.shared

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.LoginError
import com.ratiod.portalprobe.data.NativeBackend
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.jsonOf
import com.ratiod.portalprobe.data.strOrNull
import com.ratiod.portalprobe.logic.FlavorText
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.rememberSpin
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.Fonts
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.random.Random

val LoginBlue = Color(0xFF0C30FF)
val Lime = Color(0xFFCEFF1C)
private val Red300 = Color(0xFFFCA5A5)
private val Red400 = Color(0xFFF87171)
private val Red950 = Color(0xFF450A0A)
private val Red500 = Color(0xFFEF4444)
private val LoginEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** components/shared/LoginPage.tsx */
@Composable
fun LoginScreen() {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var portal by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var loadingCaptcha by remember { mutableStateOf(false) }
    val bgError by AppState.loginBgError.collectAsState()
    var error by remember { mutableStateOf("") }
    var captchaInput by remember { mutableStateOf("") }
    var captchaImage by remember { mutableStateOf<String?>(null) }
    var ocrStatus by remember { mutableStateOf<String?>(null) }
    var cdigest by remember { mutableStateOf<String?>(null) }
    var captchaFields by remember { mutableStateOf<JsonElement?>(null) }
    var domainFieldName by remember { mutableStateOf("dtoken_x") }
    var captchaFieldName by remember { mutableStateOf("cptoken_x") }
    var randomDelimiter by remember { mutableStateOf("0000") }
    var exiting by remember { mutableStateOf(false) }

    // Portal: TinyOCR solves the captcha on submit (the core loads its own challenge), so
    // the manual box only appears once a login comes back with a challenge OCR couldn't pass.
    val showCaptcha = captchaImage != null && (!portal || ocrStatus != "available" || captchaInput.isNotBlank())

    fun resetCaptcha() { captchaImage = null; ocrStatus = null; cdigest = null; captchaInput = "" }

    fun fetchPortalCaptcha() {
        loadingCaptcha = true
        error = ""
        scope.launch {
            try {
                val res = NativeBackend.fetch("/portal/captcha")
                val d = res.body
                if (res.ok) {
                    captchaImage = d["captcha_image"].strOrNull ?: d["image"].strOrNull
                    cdigest = d["session"].strOrNull ?: d["cdigest"].strOrNull
                    ocrStatus = d["ocrStatus"].strOrNull
                    captchaInput = ""
                    d["loginFormFields"]?.let { captchaFields = it }
                    d["domainFieldName"].strOrNull?.let { domainFieldName = it }
                    d["captchaFieldName"].strOrNull?.let { captchaFieldName = it }
                    d["randomDelimiter"].strOrNull?.let { randomDelimiter = it }
                } else error = d["detail"].strOrNull ?: "Could not fetch security check"
            } catch (e: Exception) {
                error = e.message ?: "Failed to reach Student Portal"
            } finally {
                loadingCaptcha = false
            }
        }
    }

    fun applyCaptchaError(e: LoginError, fallback: String) {
        captchaImage = e.image
        cdigest = e.cdigest
        if (e.ocrStatus != null) ocrStatus = e.ocrStatus else if (e.type == "WRONG_CAPTCHA") ocrStatus = "uncertain"
        e.loginFormFields?.let { captchaFields = it }
        e.domainFieldName?.let { domainFieldName = it }
        e.captchaFieldName?.let { captchaFieldName = it }
        e.randomDelimiter?.let { randomDelimiter = it }
        error = e.message ?: fallback
        captchaInput = ""
    }

    // a login handed off to onboarding failed: resume here (with its captcha challenge, if any)
    LaunchedEffect(bgError) {
        val e = bgError ?: return@LaunchedEffect
        AppState.loginBgError.value = null
        AppState.lastLogin?.let { (wasPortal, c) ->
            portal = wasPortal
            username = (c["username"].strOrNull ?: "").let { if (!wasPortal) it.removeSuffix("@srmist.edu.in") else it }
            password = c["password"].strOrNull ?: ""
        }
        AppState.lastLogin = null
        val le = e as? LoginError
        if (le?.isCaptcha == true) applyCaptchaError(le, "Enter the security check to continue.")
        else error = e.message ?: "Authentication failed."
    }

    fun submit() {
        if (username.isEmpty() || password.isEmpty() || loading) return
        if (portal && captchaImage != null && captchaInput.isBlank() && ocrStatus != "available" && ocrStatus != "uncertain") {
            Haptics.error(); error = "Please enter the security check characters."; return
        }
        Haptics.medium()
        focus.clearFocus()
        error = ""
        val full = if (!portal) username.trim().let { if (it.contains("@")) it else "$it@srmist.edu.in" } else username.trim()
        val saved = Storage.loadDecrypted(if (portal) "portal_cookies" else "academia_cookies")
        val creds = jsonOf(
            "username" to full, "password" to password, "cookies" to saved,
            // portal captchas are lowercase alphanumerics (the OCR vocab is [0-9a-z]); the web
            // build uppercased typed answers, which the portal rejects as wrong
            "captcha" to captchaInput.trim().let { if (portal) it.lowercase() else it }.ifEmpty { null }, "cdigest" to cdigest,
            "loginFormFields" to (captchaFields ?: JsonObject(emptyMap())), "domainFieldName" to domainFieldName,
            "captchaFieldName" to captchaFieldName, "randomDelimiter" to randomDelimiter,
        )
        // first run: hand off to onboarding immediately and let the login finish behind it
        if (Storage.get("ratiod_onboarded") != "true") {
            exiting = true
            AppState.startLoginJob(portal, creds)
            scope.launch { delay(300); AppState.onboardingPending.value = true }
            return
        }
        loading = true
        scope.launch {
            try {
                AppState.startLoginJob(portal, creds).await()
                Haptics.success()
            } catch (e: LoginError) {
                Haptics.error()
                if (e.isCaptcha) applyCaptchaError(e, "Invalid security check. Please enter the new one.")
                else { if (!portal) { captchaImage = null; cdigest = null }; error = e.message ?: "Authentication failed." }
            } catch (e: Exception) {
                Haptics.error()
                error = e.message ?: "Authentication failed."
            } finally {
                loading = false
            }
        }
    }

    // container: fade in, children stagger 0.1s after 0.2s (y 20 -> 0, 0.8s); exit: x -100%, 0.3s
    val exitX = remember { Animatable(0f) }
    LaunchedEffect(exiting) { if (exiting) exitX.animateTo(1f, tween(300, easing = LoginEase)) }

    BoxWithConstraints(Modifier.fillMaxSize().background(LoginBlue)) {
        val w = constraints.maxWidth.toFloat()
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer { translationX = -w * exitX.value; alpha = 1f - exitX.value }
                .safePadding(top = 32.dp, bottom = 32.dp)
                .imePadding()
                .padding(horizontal = 32.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Txt("ratio'd", 36f, Lime, Modifier.loginItem(200), role = FontRole.Urbanosta, leading = 1f, tracking = -0.05f, case = Case.Lower)

            Column(
                Modifier.loginItem(300).fillMaxWidth().widthIn(max = 576.dp).padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ModeTab("academia", !portal) {
                        if (portal) Haptics.selection()
                        portal = false; error = ""; resetCaptcha()
                    }
                    Txt("/", 12f, Color.White.copy(alpha = 0.2f), role = FontRole.Mono)
                    ModeTab("student portal", portal) {
                        if (!portal) Haptics.selection()
                        portal = true; error = ""; resetCaptcha()
                    }
                }

                Column {
                    FieldLabel(if (portal) "NetID / Reg No" else "NetID")
                    UnderlineField {
                        LoginInput(username, { username = it }, "ab1234", Modifier.weight(1f), 30f,
                            keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrectEnabled = false))
                        if (!portal && !username.contains("@")) {
                            Txt("@srmist.edu.in", 20f, Color.White.copy(alpha = 0.3f), Modifier.padding(end = 8.dp), role = FontRole.Aonic, case = Case.Lower, softWrap = false, maxLines = 1)
                        }
                    }
                }

                Column {
                    FieldLabel("Password")
                    UnderlineField {
                        LoginInput(password, { password = it }, "••••••••", Modifier.weight(1f), 30f,
                            transform = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                            onGo = ::submit)
                        Box(Modifier.padding(end = 8.dp).tap { Haptics.selection(); showPassword = !showPassword }) {
                            LucideIcon(if (showPassword) Lucide.EyeOff else Lucide.Eye, Color.White.copy(alpha = 0.4f), size = 18.dp)
                        }
                    }
                }

                AnimatedVisibility(showCaptcha, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            FieldLabel(if (ocrStatus == "available") "Security Check · OCR will try first" else "Security Check · optional", Modifier.weight(1f))
                            Row(Modifier.tap(enabled = !loadingCaptcha) { Haptics.selection(); fetchPortalCaptcha() },
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val spin = rememberSpin()
                                LucideIcon(Lucide.RefreshCw, Color.White.copy(alpha = 0.4f), Modifier.graphicsLayer { if (loadingCaptcha) rotationZ = spin.value }, size = 12.dp)
                                Txt("reload", 10f, Color.White.copy(alpha = 0.4f), role = FontRole.Mono, tracking = 0.05f, case = Case.Upper)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            UnderlineField(vertical = 8.dp) {
                                LoginInput(captchaInput, { captchaInput = it }, "type only if OCR does not work", Modifier.weight(1f), 24f,
                                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                                    onGo = ::submit)
                            }
                            CaptchaImage(captchaImage)
                        }
                    }
                }

                Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    AnimatedVisibility(error.isNotEmpty(), enter = fadeIn() + slideInVertically { -it / 4 }, exit = fadeOut()) {
                        Row(
                            Modifier.padding(bottom = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(Red950.copy(alpha = 0.5f)).border(1.dp, Red500.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LucideIcon(Lucide.AlertCircle, Red400, Modifier.padding(top = 2.dp), size = 15.dp)
                            Txt(error, 12f, Red300, role = FontRole.Mono, case = Case.Upper, leading = 1.375f)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().alpha(if (loading) 0.3f else 1f)
                            .drawBehind { drawLine(Color.White, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                            .tap(enabled = !loading, onClick = ::submit).padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(if (loading) "WAIT_" else "signin", 30f, Color.White, role = FontRole.Aonic, case = if (loading) Case.None else Case.Lower)
                        if (loading) {
                            val spin = rememberSpin()
                            LucideIcon(Lucide.Loader2, Color.White, Modifier.graphicsLayer { rotationZ = spin.value }, size = 30.dp)
                        } else LucideIcon(Lucide.ArrowRight, Color.White, size = 36.dp)
                    }
                }
            }
        }

        AnimatedVisibility(loading, enter = fadeIn(), exit = fadeOut()) { LoadingPage() }

        // app/login/page.tsx: a lime panel wipes off to the left on entry (0.6s, ease [0.16,1,0.3,1])
        val wipe = remember { Animatable(0f) }
        LaunchedEffect(Unit) { wipe.animateTo(1f, tween(600, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f))) }
        if (wipe.value < 1f) Box(Modifier.fillMaxSize().graphicsLayer { translationX = -w * wipe.value }.background(Lime))
    }
}

@Composable
private fun Modifier.loginItem(delayMs: Int): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); p.animateTo(1f, tween(800, easing = LoginEase)) }
    return this.graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 20.dp.toPx() }
}

@Composable
private fun ModeTab(label: String, active: Boolean, onClick: () -> Unit) {
    val a by animateFloatAsState(if (active) 1f else 0f, tween(150), label = "mode")
    val col = androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.4f), Lime, a)
    Box(
        Modifier.tap(onClick = onClick).padding(bottom = 4.dp)
            .drawBehind { if (a > 0f) { val t = 1.5.dp.toPx(); drawLine(Lime.copy(alpha = a), Offset(0f, size.height - t / 2), Offset(size.width, size.height - t / 2), t) } },
    ) {
        Txt(label, 11f, col, role = FontRole.Mono, tracking = 0.25f, case = Case.Upper)
    }
}

@Composable
private fun FieldLabel(text: String, modifier: Modifier = Modifier) =
    Txt(text, 10f, Color.White.copy(alpha = 0.6f), modifier, role = FontRole.Mono, tracking = 0.3f, case = Case.Upper)

/** `flex items-center border-b-[1.5px] border-white focus-within:border-[#ceff1c]` */
@Composable
private fun UnderlineField(vertical: androidx.compose.ui.unit.Dp = 12.dp, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val a by animateFloatAsState(if (focused) 1f else 0f, tween(150), label = "focus")
    val line = androidx.compose.ui.graphics.lerp(Color.White, Lime, a)
    Row(
        Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }
            .drawBehind { val t = 1.5.dp.toPx(); drawLine(line, Offset(0f, size.height - t / 2), Offset(size.width, size.height - t / 2), t) }
            .padding(vertical = vertical),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun LoginInput(
    value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier, size: Float,
    transform: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onGo: (() -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    val style = TextStyle(color = Color.White, fontSize = size.sp, fontFamily = Fonts.Aonic, lineHeight = (size * 1.2f).sp)
    BasicTextField(
        value, onChange, modifier, singleLine = true, textStyle = style,
        cursorBrush = SolidColor(Lime), visualTransformation = transform, keyboardOptions = keyboard,
        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }, onGo = { onGo?.invoke() }),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Txt(placeholder, size, Color.White.copy(alpha = 0.1f), role = FontRole.Aonic, maxLines = 1, softWrap = false)
                inner()
            }
        },
    )
}

@Composable
private fun CaptchaImage(dataUrl: String?) {
    val bmp = remember(dataUrl) {
        runCatching {
            val b64 = dataUrl!!.substringAfter("base64,", dataUrl)
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    Box(Modifier.height(48.dp).clip(RoundedCornerShape(4.dp)).background(Color.White).padding(4.dp), contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp, "CAPTCHA", Modifier.fillMaxHeight(), contentScale = ContentScale.FillHeight)
    }
}

/** components/shared/LoadingPage.tsx */
@Composable
fun LoadingPage() {
    var progress by remember { mutableFloatStateOf(0f) }
    var flavor by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(400); if (progress < 95f) progress += Random.nextFloat() * 10f } }
    LaunchedEffect(Unit) { while (true) { delay(2500); flavor = (flavor + 1) % FlavorText.loading.size } }
    val shown by animateFloatAsState(progress, tween(300, easing = com.ratiod.portalprobe.ui.common.EaseInOut), label = "progress")

    Box(Modifier.fillMaxSize().background(LoginBlue).tap {}.padding(32.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().widthIn(max = 448.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Txt("ratio'd", 36f, Lime, role = FontRole.Urbanosta, tracking = -0.05f, case = Case.Lower)
                    Txt("${Math.round(progress)}%", 10f, Lime.copy(alpha = 0.6f), Modifier.padding(bottom = 4.dp), role = FontRole.Mono, tracking = 0.1f, case = Case.Upper)
                }
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((shown / 100f).coerceIn(0f, 1f)).background(Lime))
                }
            }
            Box(Modifier.heightIn(min = 42.dp)) {
                AnimatedContent(flavor, transitionSpec = {
                    (fadeIn(tween(300)) + slideInHorizontally(tween(300)) { -it / 30 }) togetherWith
                        (fadeOut(tween(300)) + slideOutHorizontally(tween(300)) { it / 30 })
                }, label = "flavor") { i ->
                    Txt(FlavorText.loading[i], 14f, Color.White.copy(alpha = 0.4f), role = FontRole.Aonic, case = Case.Lower, leading = 1.43f)
                }
            }
        }
    }
}
