package com.ratiod.portalprobe.ui.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.ui.common.backPreview
import com.ratiod.portalprobe.ui.common.rememberPredictiveBack
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.data.UpdateHistoryItem
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.obj
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.ui.common.FullSheet
import com.ratiod.portalprobe.ui.common.blockTouches
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.glass
import dev.chrisbanes.haze.hazeSource
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.icons.LucideIconData
import com.ratiod.portalprobe.ui.minimal.fmt2
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Several classes these pages use on the web (text-theme-text/30, bg-theme-surface/30,
// bg-theme-highlight/5, bg-theme-text, from-theme-bg ...) are undefined there, so they
// render as inherited text colour / no fill. Mirrored as rendered.

// ---------------------------------------------------------------- CourseDetailsPage.tsx

@Composable
fun CourseDetailsPage(open: Boolean, onClose: () -> Unit) {
    val c = R8.colors
    val data by AppState.userData.collectAsState()
    AnimatedVisibility(
        open,
        enter = slideInHorizontally(framerSpring<IntOffset>(25f, 200f)) { it },
        exit = slideOutHorizontally(framerSpring<IntOffset>(25f, 200f)) { it },
    ) {
        val back = rememberPredictiveBack(open, onClose)
        val groups = remember(data) {
            val g = LinkedHashMap<String, MutableList<JsonObject>>()
            data["courses"].obj?.values?.forEach { e ->
                val cur = e as? JsonObject ?: return@forEach
                val creds = cur["credits"].str?.takeIf { it.isNotEmpty() } ?: "0"
                val list = g.getOrPut(creds) { mutableListOf() }
                if (list.none { it["code"].str == cur["code"].str }) list += cur
            }
            g.entries.sortedByDescending { it.key.toDoubleOrNull() ?: 0.0 }
        }
        val haze = dev.chrisbanes.haze.rememberHazeState()
        Box(Modifier.fillMaxSize().backPreview(back).background(c.bg).blockTouches()) {
            Column(Modifier.fillMaxSize().hazeSource(haze)) {
                Row(
                    Modifier.fillMaxWidth().safePadding(top = 48.dp, gap = 16.dp).padding(horizontal = 32.dp).padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(0.9f, onClick = onClose), contentAlignment = Alignment.Center) {
                        LucideIcon(Lucide.X, c.text, size = 24.dp, strokeWidth = 2.5f)
                    }
                    Txt("Courses", 24f, c.text, weight = FontWeight.Bold, role = FontRole.Heading, tracking = -0.05f)
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 160.dp)) {
                    if (groups.isEmpty()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 80.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            LucideIcon(Lucide.BookOpen, c.muted, Modifier.alpha(0.2f), size = 48.dp)
                            Txt("No courses found.", 14f, c.muted, weight = FontWeight.Medium)
                        }
                    }
                    groups.forEach { (credits, list) ->
                        Column(Modifier.padding(bottom = 48.dp)) {
                            Row(Modifier.padding(horizontal = 8.dp).padding(bottom = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Txt("$credits credit courses", 10f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.3f, case = Case.Upper, softWrap = false)
                                Box(Modifier.weight(1f).height(1.dp).alpha(0.4f).background(c.border))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                list.forEachIndexed { i, course -> CourseCard(course, Modifier.entrance(i * 50, yFrom = 20f, yDurationMs = 400, opacityDurationMs = 400)) }
                            }
                        }
                    }
                }
            }
            // "Back to Settings": on the web this was bg-coloured text on nothing (bg-theme-text is
            // undefined) and unreadable; here it gets the nav pill's glass so it reads on any theme
            Box(Modifier.align(Alignment.BottomCenter).safePadding(bottom = 24.dp, gap = 24.dp).padding(horizontal = 24.dp)) {
                val shape = CircleShape
                Box(
                    Modifier.pressTap(0.95f, onClick = onClose).glass(haze, shape).padding(horizontal = 28.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Txt("back to settings", 12f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: JsonObject, modifier: Modifier) {
    val c = R8.colors
    val shape = RoundedCornerShape(32.dp)
    Column(modifier.fillMaxWidth().heightIn(min = 170.dp).clip(shape).background(c.surface).border(1.dp, c.border, shape)
        .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(course["code"].str ?: "", 10f, c.text, Modifier.weight(1f), weight = FontWeight.Black, tracking = 0.2f, case = Case.Upper)
            Box(Modifier.height(24.dp).clip(CircleShape).background(c.text10).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Txt(course["raw_type"].str ?: course["type"].str ?: "", 9f, c.muted, weight = FontWeight.Bold, tracking = 0.1f, leading = 1f, case = Case.Upper, softWrap = false)
            }
        }
        Txt((course["name"].str ?: "").lowercase(), 24f, c.text, weight = FontWeight.Black, role = FontRole.Heading,
            tracking = -0.05f, leading = 1.05f, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).background(c.bg).border(1.dp, c.border, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.MapPin, c.text, size = 14.dp)
                }
                Column {
                    Txt("venue", 8f, c.text, Modifier.padding(bottom = 4.dp), weight = FontWeight.Black, tracking = 0.15f, leading = 1f, case = Case.Upper)
                    Txt(course["room"].str?.takeIf { it.isNotEmpty() } ?: "N/A", 13f, c.text, weight = FontWeight.Bold, leading = 1f, case = Case.Upper, softWrap = false)
                }
            }
            Column(Modifier.weight(1f).padding(start = 16.dp), horizontalAlignment = Alignment.End) {
                Txt("faculty", 8f, c.text, Modifier.padding(bottom = 4.dp), weight = FontWeight.Black, tracking = 0.15f, leading = 1f, case = Case.Upper)
                Txt((course["faculty"].str ?: "").lowercase(), 13f, c.text, weight = FontWeight.Bold, leading = 1f, case = Case.Capitalize,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, align = TextAlign.End)
            }
        }
    }
}

// ---------------------------------------------------------------- WhatsNew.tsx

private class Update(val icon: LucideIconData, val title: String, val desc: String, val isNew: Boolean)

private val Updates = listOf(
    Update(Lucide.Clock, "History Logging", "keep track of every attendance shift and mark update from the last 48 hours in your settings log", true),
    Update(Lucide.UserCircle2, "Avatar Customisation", "randomise your profile avatar with new seeds until you find the perfect one from the settings page", true),
    Update(Lucide.Calendar, "Recover Dates", "see exactly which dates you need to attend to hit your attendance targets", true),
    Update(Lucide.BarChart3, "OD/ML Prediction", "we have more accurate logic for predicting leaves and od/ml stuff", true),
    Update(Lucide.CheckCircle2, "Bug Fixes", "fixed sum bugs and improved stability. if something still breaks just shout in the community", false),
)

private val SlideEase = CubicBezierEasing(0.6f, 0.05f, 0.01f, 0.9f)

@Composable
fun WhatsNew(open: Boolean, onClose: () -> Unit) {
    val c = R8.colors
    AnimatedVisibility(open, enter = slideInHorizontally(tween(500, easing = SlideEase)) { it }, exit = slideOutHorizontally(tween(350, easing = EaseIn)) { it }) {
        val back = rememberPredictiveBack(open, onClose)
        Column(Modifier.fillMaxSize().backPreview(back).background(c.bg).blockTouches().safePadding(top = 32.dp, bottom = 32.dp, gap = 16.dp).padding(horizontal = 32.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("ratio'd", 24f, c.text, Modifier.weight(1f), weight = FontWeight.Black, role = FontRole.Urbanosta, tracking = -0.05f, case = Case.Lower)
                Box(Modifier.size(48.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).pressTap(0.95f, onClick = onClose), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, c.text, size = 24.dp)
                }
            }
            Txt("what's\nnew.", 40f, c.text, Modifier.padding(bottom = 32.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.9f, case = Case.Lower)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(40.dp)) {
                Updates.forEach { u ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LucideIcon(u.icon, c.highlight, size = 18.dp)
                            Txt(u.title, 14f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
                        }
                        if (u.isNew) Box {
                            Txt("NEW", 9f, c.bg, Modifier.clip(CircleShape).background(c.highlight).padding(horizontal = 8.dp, vertical = 2.dp),
                                weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f)
                        }
                        Txt(u.desc, 12f, c.text, Modifier.alpha(0.7f), weight = FontWeight.Bold, role = FontRole.Heading, leading = 1.625f)
                    }
                }
            }
            Box(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.emphasis).pressTap(0.98f, onClick = onClose).padding(vertical = 20.dp),
                contentAlignment = Alignment.Center) {
                Txt("awesome", 16f, c.bg, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
            }
        }
    }
}

// ---------------------------------------------------------------- UpdateHistory.tsx

@Composable
fun UpdateHistory(open: Boolean, onClose: () -> Unit) {
    val c = R8.colors
    val history by AppState.updateHistory.collectAsState()
    FullSheet(open, onClose, c.bg, enterSpec = framerSpring(30f, 250f), closeDistance = 150f, elastic = 0.6f, enterFromRight = true) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        fun label(it: UpdateHistoryItem): String {
            val d = Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate()
            return if (d == today) "today" else if (d == today.minusDays(1)) "yesterday" else "earlier"
        }
        val grouped = history.groupBy(::label)
        val sections = listOf("today", "yesterday").filter { !grouped[it].isNullOrEmpty() }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().safePadding(top = 40.dp, gap = 16.dp).padding(horizontal = 32.dp).padding(bottom = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).pressTap(0.9f, onClick = onClose), contentAlignment = Alignment.Center) {
                    LucideIcon(Lucide.X, c.text, size = 20.dp)
                }
                Box(Modifier.weight(1f))
                Row(Modifier.clip(CircleShape).background(c.surface).border(1.dp, c.border, CircleShape).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucideIcon(Lucide.Clock, c.highlight, size = 14.dp)
                    Txt("history", 10f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp).padding(bottom = 128.dp)) {
                Txt("updates\nlog", 80f, c.text, Modifier.padding(bottom = 48.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 0.8f, case = Case.Lower)
                if (sections.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 80.dp).alpha(0.2f), horizontalAlignment = Alignment.CenterHorizontally) {
                        LucideIcon(Lucide.Clock, c.text, size = 48.dp, strokeWidth = 1f)
                        Txt("no history found", 10f, c.text, Modifier.padding(top = 24.dp), weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.3f, case = Case.Upper)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(64.dp)) {
                    sections.forEach { section ->
                        Column(verticalArrangement = Arrangement.spacedBy(32.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Txt(section, 11f, c.highlight, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.3f, case = Case.Upper, softWrap = false)
                                Box(Modifier.weight(1f).height(1.5.dp)) // bg-theme-text/10: undefined
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(40.dp)) {
                                grouped[section]!!.forEach { item ->
                                    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                                        item.diff.attendanceChanges.forEach { ch ->
                                            val oldSafe = ch.oldPercent >= 75; val newSafe = ch.newPercent >= 75
                                            val degraded = (oldSafe && !newSafe) || (oldSafe && newSafe && ch.newMargin < ch.oldMargin) || (!oldSafe && !newSafe && ch.newMargin > ch.oldMargin)
                                            HistoryCard(ch.course, "attendance") {
                                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(Modifier.weight(1f)) {
                                                        Txt(ch.oldMargin.toString(), 35.2f, c.text, Modifier.alpha(0.4f), weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                                                        Txt(if (oldSafe) "margin" else "recover", 9f, c.text, Modifier.padding(top = 4.dp).alpha(0.4f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                                                    }
                                                    LucideIcon(Lucide.ArrowRight, c.highlight, Modifier.alpha(0.4f), size = 32.dp)
                                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                                        Txt(ch.newMargin.toString(), 56f, if (degraded) c.secondary else c.highlight, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                                                        Txt("${if (newSafe) "margin" else "recover"} • ${Math.round(ch.newPercent)}%", 10f, c.text, Modifier.padding(top = 4.dp),
                                                            weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper, align = TextAlign.End)
                                                    }
                                                }
                                            }
                                        }
                                        item.diff.newMarks.forEach { m ->
                                            HistoryCard(m.course, "marks") {
                                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                                    Column(Modifier.weight(1f)) {
                                                        Txt(fmt2(m.score), 56f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = -0.05f, leading = 1f)
                                                        Txt("/${fmt2(m.max)} • ${m.test}", 10f, c.text, Modifier.padding(top = 4.dp).alpha(0.6f), weight = FontWeight.Bold, tracking = 0.1f, case = Case.Upper)
                                                    }
                                                    Txt("published", 10f, c.bg, Modifier.clip(RoundedCornerShape(16.dp)).background(c.highlight).padding(horizontal = 16.dp, vertical = 8.dp),
                                                        weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.1f, case = Case.Upper)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(course: String, tag: String, body: @Composable () -> Unit) {
    val c = R8.colors
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.5.dp, c.border, shape).padding(24.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(course.lowercase(), 18f, c.text, Modifier.weight(1f, fill = false).widthIn(max = 220.dp), weight = FontWeight.Black, role = FontRole.Heading,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.weight(1f))
            Txt(tag, 8f, c.text, Modifier.alpha(0.6f).clip(CircleShape).border(1.dp, c.border, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                weight = FontWeight.Black, tracking = 0.1f, case = Case.Upper)
        }
        body()
    }
}
