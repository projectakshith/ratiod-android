package com.ratiod.portalprobe.ui.minimal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.logic.MessMenu
import com.ratiod.portalprobe.ui.common.FullSheet
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.Rule
import com.ratiod.portalprobe.ui.common.framerSpring
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.common.tap
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.Tw

private val DAYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
private val MEALS = listOf("breakfast", "lunch", "snacks", "dinner")
private val CATEGORY_LABEL = mapOf("mains" to "mains", "gravies" to "gravies & curries", "specials" to "specials", "extras" to "sides & drinks")

fun categorizeItem(item: String): String {
    val l = item.lowercase()
    fun any(vararg w: String) = w.any { l.contains(it) }
    return when {
        any("chicken", "mutton", "fish", "egg", "omlet", "paneer") -> "specials"
        any("rice", "pulao", "pulav", "briyani", "bath", "poori", "chapathi", "paratha", "bhatura", "luchi", "idly", "dosa",
            "uthappam", "pongal", "upma", "kichadi", "poha", "sevai", "noodles", "pastha", "vadai", "vada", "pav bhaji", "puff",
            "bun", "sundal", "bonda", "cake", "brownie", "muffin", "bajji") -> "mains"
        any("tea", "coffee", "milk", "juice", "kanji", "sweet", "payasam", "halwa", "jamun", "ice cream", "fruit", "banana",
            "bread", "butter", "jam", "pickle", "fryum", "chips", "french fry", "salad", "curd", "raitha", "podi", "oil") -> "extras"
        else -> "gravies"
    }
}

fun foodEmoji(name: String): String {
    val n = name.lowercase()
    fun any(vararg w: String) = w.any { n.contains(it) }
    return when {
        any("bread", "pav") -> "🍞"
        any("butter") -> "🧈"
        any("jam") -> "🍓"
        any("egg", "omlet") -> "🥚"
        any("milk", "tea", "coffee") -> "☕"
        any("chicken") -> "🍗"
        any("mutton", "meat") -> "🍖"
        any("fish") -> "🐟"
        any("paneer") -> "🧀"
        any("rice", "pulao", "briyani", "pulav", "bath") -> "🍚"
        any("dosa", "idly", "pongal", "uthappam") -> "🥞"
        any("chapathi", "paratha", "poori", "luchi", "bhatura") -> "🫓"
        any("salad") -> "🥗"
        any("fruit", "banana") -> "🍌"
        any("ice cream", "sweet", "halwa", "jamun", "payasam") -> "🍨"
        any("juice") -> "🥤"
        any("dal", "sambar", "rasam", "kuruma", "kootu") -> "🍲"
        any("chips", "fryums") -> "🥨"
        else -> "🍛"
    }
}

/** MessModal (mobile drawer): spring(damping 25, stiffness 200), drag past 150px closes. */
@Composable
fun MessModal(isOpen: Boolean, onClose: () -> Unit) {
    val c = R8.colors
    FullSheet(isOpen, onClose, c.bg, enterSpec = framerSpring(25f, 200f), closeDistance = 150f, elastic = 0.6f) {
        Column(Modifier.fillMaxSize().safePadding(top = 40.dp, bottom = 32.dp).padding(horizontal = 24.dp)) {
            SheetHandle()
            MessMobileView(onClose)
        }
    }
}

@Composable
private fun MessMobileView(onClose: () -> Unit) {
    val c = R8.colors
    val initial = remember { currentMealAndDay() }
    var day by remember { mutableStateOf(initial.first) }
    var meal by remember { mutableStateOf(initial.second) }
    val items = MessMenu.weekly[day]?.get(meal) ?: emptyList()
    val timing = MessMenu.timings[meal]
    val segments = remember(items) {
        val groups = items.groupBy { categorizeItem(it) }
        listOf("mains", "gravies", "specials", "extras").mapNotNull { k -> groups[k]?.let { k to it } }
    }

    Column(Modifier.fillMaxSize()) {
        SheetHeader("MESS MENU", "srm ist ktr campus • weekly schedule", c.highlight, Modifier.padding(bottom = 32.dp)) { Haptics.selection(); onClose() }

        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt("$day • $meal", Tw.xs, c.highlight, weight = FontWeight.Bold, role = FontRole.Heading, tracking = 0.2f, case = Case.Lower, softWrap = false)
            Rule(c.text10, 1.dp, Modifier.weight(1f))
            Txt("⏰ ${timing?.label ?: ""}", 11f, c.muted, weight = FontWeight.Bold, role = FontRole.Body, softWrap = false)
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            val shape = RoundedCornerShape(24.dp)
            if (segments.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.5.dp, c.borderSubtle, shape)) {
                    segments.forEachIndexed { ci, (cat, list) ->
                        if (ci > 0) Rule(c.text10, 1.dp)
                        Row(Modifier.fillMaxWidth().background(c.surface.copy(alpha = c.surface.alpha * 0.6f)).padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Txt(CATEGORY_LABEL[cat] ?: cat, 11f, c.highlight, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.2f, case = Case.Upper)
                            Txt("${list.size} ${if (list.size == 1) "item" else "items"}", 10f, c.muted, weight = FontWeight.Bold, role = FontRole.Body, tracking = Tw.wider, case = Case.Upper)
                        }
                        list.forEach { item ->
                            Rule(c.text.copy(alpha = c.text.alpha * 0.06f), 1.dp)
                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Txt(foodEmoji(item), Tw.xl, c.text, leading = Tw.none, role = FontRole.Sans, control = true)
                                Txt(item, 15f, c.text, weight = FontWeight.Bold, role = FontRole.Body, leading = Tw.snug, case = Case.Lower, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().clip(shape).background(c.card).border(1.5.dp, c.borderSubtle, shape).padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                    Txt("no menu items listed", Tw.sm, c.muted, weight = FontWeight.Medium, leadingPx = Tw.smLh)
                }
            }
        }

        // thumb zone
        Column(Modifier.fillMaxWidth()) {
            Rule(c.text10, 1.dp)
            Column(Modifier.padding(top = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).border(1.dp, c.borderSubtle, RoundedCornerShape(16.dp)).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MEALS.forEach { m ->
                        val sel = meal == m
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (sel) c.text else androidx.compose.ui.graphics.Color.Transparent)
                            .tap { Haptics.selection(); meal = m }.padding(vertical = 8.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            Txt(m, 11f, if (sel) c.bg else c.text, weight = FontWeight.Bold, role = FontRole.Heading, tracking = Tw.wider, case = Case.Lower, control = true)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DAYS.forEach { d ->
                        val sel = day == d
                        val mod = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (sel) c.text else c.surface)
                            .let { if (sel) it else it.border(1.dp, c.borderSubtle, RoundedCornerShape(12.dp)) }
                        Column(mod.tap { Haptics.selection(); day = d }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Txt(d.take(3), 11f, if (sel) c.bg else c.text, weight = FontWeight.Bold, role = FontRole.Heading, leading = Tw.leadTight, case = Case.Lower, control = true)
                            if (d == initial.first) Box(Modifier.padding(top = 2.dp).size(4.dp).background(if (sel) c.bg else c.highlight, CircleShape))
                        }
                    }
                }
            }
        }
    }
}
