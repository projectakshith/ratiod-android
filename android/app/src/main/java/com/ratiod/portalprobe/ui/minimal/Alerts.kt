package com.ratiod.portalprobe.ui.minimal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxWidth as fw
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.data.Storage
import com.ratiod.portalprobe.data.get
import com.ratiod.portalprobe.data.list
import com.ratiod.portalprobe.data.num
import com.ratiod.portalprobe.data.str
import com.ratiod.portalprobe.ui.common.FullSheet
import com.ratiod.portalprobe.ui.common.Haptics
import com.ratiod.portalprobe.ui.common.Rule
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.pressTap
import com.ratiod.portalprobe.ui.common.safePadding
import com.ratiod.portalprobe.ui.icons.Lucide
import com.ratiod.portalprobe.ui.icons.LucideIcon
import com.ratiod.portalprobe.ui.state.DashAlert
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.Tw
import com.ratiod.portalprobe.ui.theme.rememberTxtStyle
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private val Green = Color(0xFF85A818)
private val Purple = Color(0xFF8B5CF6)
private val Red = Color(0xFFFF4D4D)

private data class Note(val id: Long, val text: String, val date: String)

private const val NOTES_KEY = "ratio_private_notes"

private fun loadNotes(): List<Note> = Storage.getJson(NOTES_KEY).list.map {
    Note(it["id"].num.toLong(), it["text"].str ?: "", it["date"].str ?: "")
}

private fun saveNotes(n: List<Note>) {
    Storage.setJson(NOTES_KEY, JsonArray(n.map {
        JsonObject(mapOf("id" to JsonPrimitive(it.id), "text" to JsonPrimitive(it.text), "date" to JsonPrimitive(it.date)))
    }))
    Storage.emit("private_notes_updated")
}

/** components/themes/minimalist/dashboard/Alerts.tsx */
@Composable
fun Alerts(isOpen: Boolean, onClose: () -> Unit, exams: List<DashAlert>, breaks: List<DashAlert>) {
    val c = R8.colors
    FullSheet(isOpen, onClose, c.bg) {
        var notes by remember { mutableStateOf(loadNotes()) }
        var newNote by remember { mutableStateOf("") }
        fun add() {
            if (newNote.isBlank()) return
            notes = listOf(Note(System.currentTimeMillis(), newNote, "just now")) + notes
            saveNotes(notes)
            newNote = ""
        }

        Column(Modifier.fillMaxSize().imePadding().safePadding(top = 40.dp, bottom = 24.dp).padding(horizontal = 24.dp)) {
            SheetHandle()
            SheetHeader("ALERTS", "official & personal", Green, Modifier.padding(bottom = 24.dp), subGap = 6) { Haptics.selection(); onClose() }

            // staggerChildren 0.05, delayChildren 0.02; items spring(450, 30) from y -20 scale .98
            var i = 0
            fun d() = 20 + 50 * (i++)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(40.dp)) {
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionRule("my private notes", Green, 0.2f)
                    if (notes.isEmpty()) EmptyLines(Modifier.entrance(d(), yFrom = -20f, scaleFrom = 0.98f))
                    else notes.forEach { note ->
                        Box(Modifier.fillMaxWidth().entrance(d(), yFrom = -20f, scaleFrom = 0.98f).clip(RoundedCornerShape(20.dp)).background(c.card)
                            .border(1.5.dp, c.borderSubtle, RoundedCornerShape(20.dp)).padding(16.dp)) {
                            Column {
                                Txt(note.text, 15f, c.text, Modifier.padding(end = 32.dp, bottom = 12.dp), FontWeight.Bold, FontRole.Body, leading = Tw.snug, case = Case.Lower)
                                Txt(note.date, 10f, c.muted, weight = FontWeight.Bold, role = FontRole.Heading, tracking = Tw.widest, case = Case.Upper)
                            }
                            Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(32.dp).clip(CircleShape).background(c.surface)
                                .pressTap { Haptics.selection(); notes = notes.filter { it.id != note.id }; saveNotes(notes) },
                                contentAlignment = Alignment.Center) { LucideIcon(Lucide.Trash2, c.subtle, size = 14.dp) }
                        }
                    }
                }
                AlertSection("assessments", Purple, exams, "exam", ::d)
                AlertSection("upcoming breaks", Red, breaks, "holiday", ::d)
            }

            // composer
            Column(Modifier.fillMaxWidth().background(c.bg)) {
                Rule(c.borderSubtle, 1.dp)
                Row(
                    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)
                        .border(1.dp, c.borderSubtle, RoundedCornerShape(20.dp)).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(40.dp).background(c.surface, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        LucideIcon(Lucide.Lock, c.muted, size = 18.dp, strokeWidth = 2.5f)
                    }
                    val style = rememberTxtStyle(14f, c.text, FontWeight.Bold, FontRole.Body, control = true)
                    Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        if (newNote.isEmpty()) Txt("add a private note...", 14f, com.ratiod.portalprobe.ui.common.PlaceholderGray.copy(alpha = 0.25f), weight = FontWeight.Medium, role = FontRole.Body, control = true)
                        BasicTextField(
                            newNote, { newNote = it.lowercase() }, Modifier.fillMaxWidth(), textStyle = style, singleLine = true,
                            cursorBrush = SolidColor(c.text),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { add() }),
                        )
                    }
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(c.text).pressTap { Haptics.light(); add() }, contentAlignment = Alignment.Center) {
                        LucideIcon(Lucide.Plus, c.bg, size = 20.dp, strokeWidth = 3f)
                    }
                }
                Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                    Txt("note will only be visible to you", 10f, c.muted, weight = FontWeight.Bold, role = FontRole.Body, tracking = 0.1f, case = Case.Lower)
                }
            }
        }
    }
}

@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(bottom = 24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.width(48.dp).height(6.dp).background(R8.colors.text10, CircleShape))
    }
}

/** The big uppercase title + coloured subtitle + round close button used by full sheets. */
@Composable
fun SheetHeader(title: String, sub: String, subColor: Color, modifier: Modifier = Modifier, subGap: Int = 8, onClose: () -> Unit) {
    val c = R8.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Txt(title, 32f, c.text, weight = FontWeight.Black, role = FontRole.Heading, tracking = 0.15f, leading = 1f, case = Case.Upper)
            Txt(sub, 10f, subColor, Modifier.padding(top = subGap.dp), FontWeight.Bold, FontRole.Body, tracking = 0.2f, case = Case.Lower)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.surface).pressTap(onClick = onClose), contentAlignment = Alignment.Center) {
            LucideIcon(Lucide.X, c.text, size = 20.dp, strokeWidth = 2.5f)
        }
    }
}

@Composable
private fun SectionRule(label: String, color: Color, tracking: Float) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt(label, 11f, color, weight = FontWeight.Bold, role = FontRole.Heading, tracking = tracking, case = Case.Lower, softWrap = false)
        Rule(color.copy(alpha = 0.2f), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EmptyLines(modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(vertical = 24.dp).alpha(0.3f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val col = R8.colors.text10
        listOf(1f, 0.75f, 0.5f).forEach { f -> Box(Modifier.fw(f).height(1.dp).background(col, CircleShape)) }
    }
}

@Composable
private fun AlertSection(label: String, color: Color, items: List<DashAlert>, pill: String, delay: () -> Int) {
    val c = R8.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionRule(label, color, 0.25f)
        if (items.isEmpty()) EmptyLines(Modifier.entrance(delay(), yFrom = -20f, scaleFrom = 0.98f))
        else items.forEach { a ->
            val shape = RoundedCornerShape(20.dp)
            Box(Modifier.fillMaxWidth().entrance(delay(), yFrom = -20f, scaleFrom = 0.98f).clip(shape).background(c.card).border(1.5.dp, color.copy(alpha = 0.15f), shape)) {
                Box(Modifier.align(Alignment.TopEnd).size(96.dp).background(color.copy(alpha = 0.05f), RoundedCornerShape(bottomStart = 100.dp)))
                Column(Modifier.padding(20.dp)) {
                    Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.background(color, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Txt(pill, 10f, Color.White, weight = FontWeight.Bold, role = FontRole.Body, tracking = Tw.widest, case = Case.Upper)
                        }
                        Txt(a.date, Tw.xs, c.muted, weight = FontWeight.Bold, role = FontRole.Heading, tracking = Tw.wider, case = Case.Upper)
                    }
                    Txt(a.title, 20f, c.text, Modifier.padding(bottom = 16.dp), FontWeight.Black, FontRole.Heading, Tw.wide, leading = Tw.leadTight)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        a.desc.split(" / ").forEach { sub ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surface).border(1.dp, c.borderSubtle, RoundedCornerShape(12.dp)).padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (a.desc.contains("/")) Box(Modifier.padding(top = 6.dp).size(6.dp).background(color, CircleShape))
                                Txt(sub.trim(), 15f, c.text, weight = FontWeight.Bold, role = FontRole.Body, leading = Tw.snug, case = Case.Lower)
                            }
                        }
                    }
                }
            }
        }
    }
}
