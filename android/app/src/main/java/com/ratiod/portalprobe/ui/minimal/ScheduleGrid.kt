package com.ratiod.portalprobe.ui.minimal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ratiod.portalprobe.logic.CancellationMap
import com.ratiod.portalprobe.logic.GridCell
import com.ratiod.portalprobe.logic.isClassCancelled
import com.ratiod.portalprobe.logic.toJs
import com.ratiod.portalprobe.ui.common.dashedBorder
import com.ratiod.portalprobe.ui.common.entrance
import com.ratiod.portalprobe.ui.common.viewportWidth
import com.ratiod.portalprobe.ui.theme.Case
import com.ratiod.portalprobe.ui.theme.FontRole
import com.ratiod.portalprobe.ui.theme.R8
import com.ratiod.portalprobe.ui.theme.Txt
import com.ratiod.portalprobe.ui.theme.Tw
import java.time.LocalDate

private val Sky = Color(0xFF0EA5E9)

/** components/themes/minimalist/dashboard/ScheduleGrid.tsx */
@Composable
fun ScheduleGrid(
    cells: List<GridCell>,
    selectedDay: Int,
    currentDayOrder: Int,
    isHoliday: Boolean,
    cancelled: CancellationMap,
    cancellationDate: LocalDate?,
    cols: Int = 5,
    animKey: Any? = Unit,
) {
    val rows = cells.chunked(cols)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until cols) {
                    val cell = row.getOrNull(i)
                    Box(Modifier.weight(1f)) {
                        if (cell != null) {
                            val idx = r * cols + i
                            // staggerChildren 0.02, delayChildren 0.01; y .35s / scale .3s bezier, opacity .25s easeOut
                            Slot(cell, selectedDay, currentDayOrder, isHoliday, cancelled, cancellationDate,
                                Modifier.entrance(10 + 20 * idx, yDurationMs = 350, opacityDurationMs = 250, scaleFrom = 0.98f, scaleDurationMs = 300, key = animKey))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Slot(
    cell: GridCell, selectedDay: Int, currentDayOrder: Int, isHoliday: Boolean,
    cancelledMap: CancellationMap, date: LocalDate?, modifier: Modifier,
) {
    val c = R8.colors
    val shape = RoundedCornerShape(15.dp)
    val cls = cell.cls
    if (!cell.active || cls == null) {
        // Chromium draws border-dashed as 3×width dashes; the web's borderDasharray style was ignored
        Box(modifier.fillMaxWidth().aspectRatio(1f).dashedBorder(1.5.dp, c.subtle, 15.dp, 4.5.dp, 4.5.dp))
        return
    }
    val current = cls.isCurrent && selectedDay == currentDayOrder && !isHoliday
    val isCancelled = isClassCancelled(cancelledMap, cls.toJs(), selectedDay, date)

    var bg = c.surface; var border = c.border
    var top = c.muted; var mid = c.text; var bot = c.muted
    var midWeight = FontWeight.Black
    var textAlpha = 1f
    if (current && !isCancelled) {
        bg = c.statusBoxBg(c.highlight); border = c.statusBorder(c.highlight)
        top = c.highlight; mid = c.highlight; bot = c.highlight; textAlpha = 0.7f
    } else if (cls.isPractical) {
        bg = Sky.copy(alpha = 0.1f); border = Sky.copy(alpha = 0.2f)
        top = Sky.copy(alpha = 0.6f); mid = Sky; bot = Sky.copy(alpha = 0.6f)
    }

    val vw = viewportWidth()
    val wide = vw >= 380
    val topSize = if (wide) 8f else 7f
    val midSize = if (vw >= 420) 14f else if (wide) 13f else 11f
    val botSize = if (wide) 9f else 8f

    val boxMod = if (current && !isCancelled) modifier.scale(1.05f).shadow(6.dp, shape, ambientColor = Color.Black.copy(alpha = 0.1f), spotColor = Color.Black.copy(alpha = 0.1f))
        else modifier
    Column(
        boxMod.fillMaxWidth().aspectRatio(1f).background(bg, shape).border(1.5.dp, border, shape).padding(if (wide) 4.dp else 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (wide) 2.dp else 1.dp, Alignment.CenterVertically),
    ) {
        Txt(cls.room, topSize, top, Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(bottom = 2.dp).alpha(textAlpha),
            FontWeight.Bold, FontRole.Body, Tw.tight, leading = Tw.none, case = Case.Upper, align = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Txt(cls.code, midSize, mid, Modifier.fillMaxWidth().padding(horizontal = 2.dp), midWeight, FontRole.Heading, Tw.tight,
            leading = Tw.none, case = Case.Upper, align = TextAlign.Center, overflow = TextOverflow.Clip)
        Txt(cls.time, botSize, bot, Modifier.padding(top = 2.dp).alpha(textAlpha), FontWeight.Bold, FontRole.Body, Tw.tighter,
            leading = Tw.none, align = TextAlign.Center)
        if (isCancelled) {
            Txt("(cancelled)", if (wide) 8f else 7f, c.text, Modifier.padding(top = 2.dp).fillMaxWidth().alpha(0.75f), FontWeight.Medium,
                FontRole.Body, leading = Tw.none, align = TextAlign.Center)
        }
    }
}
