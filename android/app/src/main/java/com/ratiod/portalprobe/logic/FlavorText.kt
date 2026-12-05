package com.ratiod.portalprobe.logic

/** Generated from utils/shared/flavortext.ts. */
object FlavorText {
    val header: Map<String, List<String>> = mapOf(
        "cooked" to listOf(
            "attendance is straight up cooked",
            "aint nobody savin you from this",
            "bro is just donating tuition fees at this point",
            "academic comeback? maybe in another life",
            "rest in peace to your grades",
            "yea blud, 10gpa is a myth for you",
        ),
        "danger" to listOf(
            "living life on the edge",
            "one sick leave and it's over",
            "calculated risks but you're failing math",
            "clinging to 75% like a lifeline",
        ),
        "safe" to listOf(
            "straight up academic weapon",
            "bro definitely lives in the library",
            "okay einstein, we get it",
            "we making it out of srm with ease",
        ),
    )
    val marks: Map<String, List<String>> = mapOf(
        "cooked" to listOf(
            "this is an absolute disaster blud",
            "your gpa is officially in the trenches",
            "bro is allergic to opening a book",
            "see you in the supps, no cap",
            "actual zero brain activity detected",
            "straight to supplementaries, do not pass go",
            "academic career speedrun (any%)",
        ),
        "danger" to listOf(
            "you're borderline fumbling the bag",
            "locking in is no longer a choice",
            "barely surviving the internal grind",
            "one bad paper and it's ggs",
            "clinging to passing marks for dear life",
        ),
        "safe" to listOf(
            "internals are chill, just don't ghost",
            "you're safe here, focus on other subs",
            "heavenly marks, stop overthinking",
            "all safe, just don't fumbled the sem",
            "insane academic aura you got there",
            "professor's favorite student fs",
            "blud definitely has the leaks",
            "copied know? don't even lie",
        ),
        "neutral" to listOf(
            "just the calm before the storm",
            "waiting for the downfall or the glow up",
            "aint no way you got zero marks yet",
            "suspiciously quiet records here",
        ),
        "lostO" to listOf(
            "O is cooked blud, target A+ now",
            "fumbled the O, lock in for A+ immediately",
            "O dream is dead, A+ is the move",
            "bye bye O grade, hello A+",
            "no more O for you, focus on A+ maybe?",
        ),
        "lostAPlus" to listOf(
            "A+ is a distant memory, get that A",
            "fumbled A+ asw? aim for A",
            "A+ is cooked, focus on A",
            "locking in for A now, A+ is gone",
            "bro really fumbled the A+, just get A",
        ),
        "achievable" to listOf(
            "{grade} is still on the table, don't throw",
            "don't lose more, keep the {grade} dream alive",
            "{grade} is light work if you don't fumble",
            "on track for a straight up goated grade",
            "insane internals, just don't sleep in sem",
            "you're actually doing good, keep it up",
            "maintaining the {grade} like a pro",
        ),
        "razor" to listOf(
            "you're literally on the razor's edge",
            "one mistake and your {grade} is dust",
            "requires insane precision now, good luck",
            "peak insanity, you need every mark left",
            "literally fighting for that {grade} now",
        ),
        "capped" to listOf(
            "internals capped, sem gotta be crazy",
            "reachable with finals but internals won't cut it",
            "impossible via internals alone, lock in",
        ),
    )
    val badges: Map<String, List<String>> = mapOf(
        "low" to listOf(
            "cooked",
            "ggwp",
            "fumbled",
            "skill issue",
            "holy moly",
        ),
        "mid" to listOf(
            "mid",
            "sus",
            "borderline",
            "lock in",
        ),
        "high" to listOf(
            "goated",
            "w",
            "academic weapon",
            "too ez",
        ),
    )
    val freeTime: List<String> = listOf(
        "go touch some grass",
        "hit the gym maybe?",
        "existential dread kicking in",
        "actual nap time",
        "freedom.exe not found",
    )
    val timetable: List<String> = listOf(
        "your schedule is looking tight asf.",
        "another day, another set of bunkers.",
        "may your classes be short and attendance high.",
        "the grind doesn't stop, but you can.",
    )
    val welcomes: List<String> = listOf(
        "back for more disappointment?",
        "academic comeback starts now (unlikely).",
        "zoho's favorite victim is back.",
        "don't worry, srm is just a 4 year trial.",
        "checking your downfall again?",
        "ready to fumble another day?",
        "still not dropped out? impressive.",
        "your attendance called, it's crying.",
        "back to the trenches, i see.",
        "hope you brought some brain cells today.",
        "the library is that way, Ein-stein.",
        "zoho missed you. just kidding.",
    )
    val ascii: List<String> = listOf(
        "(¬‿¬)",
        "( ͡° ͜ʖ ͡°)",
        "¯\\_(ツ)_/¯",
        "ʕ•ᴥ•ʔ",
        "(ᵔᴥ•ᵔ)",
        "( •_•)",
        "( -_•) ┳━┳",
        "(⌐■_■)",
    )
    val loading: List<String> = listOf(
        "stealing your data for the vibes ;)...",
        "fighting zoho bosses for your data...",
        "waking up the campus hamsters...",
        "kicking your other session out...",
        "decrypting your academic downfall...",
    )
    val noDataAttendance: List<String> = listOf(
        "academia forgot to update your attendance blud.",
        "attendance is ghosting you harder than your crush.",
        "zero attendance records. either you're a freshie or it's over.",
        "looks like you're officially off the grid (attendance wise).",
        "no attendance found. maybe you finally dropped out?",
    )
    val noDataMarks: List<String> = listOf(
        "marks are missing. academia is literally hibernating.",
        "your internal marks are a literal myth right now.",
        "no marks found. either you didn't write the exam or srm fumbled.",
        "marks page is looking as empty as your future.",
        "searching for your marks... found absolutely nothing.",
    )

    fun pick(list: List<String>): String = list[(Math.random() * list.size).toInt().coerceIn(0, list.size - 1)]

    /** getRandomRoast */
    fun roast(category: String, section: String = "marks"): String {
        val sec = if (section == "header") header else marks
        return pick(sec[category] ?: sec["neutral"] ?: sec.getValue("cooked"))
    }
}
