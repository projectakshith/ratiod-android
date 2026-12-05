package com.ratiod.portalprobe

import com.ratiod.portalprobe.ui.avatar.Croodles
import org.junit.Assert.assertEquals
import org.junit.Test

/** Expected values come from @dicebear/core 9.4.3 createAvatar(croodles, { seed }). */
class CroodlesTest {
    private val expected = listOf(
        listOf("default", "variant03", "variant06", null, "variant05", "variant10", null, "variant05", "#ffc700", "#ffffff"),
        listOf("abc", "variant08", "variant07", null, "variant07", "variant14", null, "variant14", "#f24e1e", "#ffffff"),
        listOf("Aarav Menon", "variant07", "variant09", null, "variant11", "variant15", null, "variant14", "#0fa958", "#ffffff"),
        listOf("RA2311003010001", "variant03", "variant09", null, "variant03", "variant16", null, "variant16", "#9747ff", "#ffffff"),
        listOf("xyz-123", "variant06", "variant01", null, "variant15", "variant06", null, "variant02", "#f24e1e", "#ffffff"),
        listOf("🙂 emoji", "variant07", "variant06", null, "variant04", "variant27", "variant01", "variant06", "#699bf7", "#ffffff"),
    )

    @Test fun picksMatchDicebear() {
        for (row in expected) {
            val p = Croodles.pick(row[0]!!)
            assertEquals(row.drop(1), listOf(p.face, p.nose, p.beard, p.mouth, p.top, p.mustache, p.eyes, p.topColor, p.baseColor))
        }
    }

    @Test fun svgMatchesDicebear() {
        val ref = javaClass.classLoader!!.getResource("croodles_ref.txt")!!.readText(Charsets.UTF_8).trim().lines()
        assertEquals(ref[0], Croodles.svg("abc"))
        assertEquals(ref[1], Croodles.svg("🙂 emoji"))
    }
}
