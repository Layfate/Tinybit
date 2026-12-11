package com.layfate.tinybit.engine

/**
 * Hand-drawn 24×24 profile pictures: a male and a female bust, each in several skin, hair and outfit
 * palettes. Templates hold fills only; the #1B1B2A outline is added around them automatically.
 */
object Avatars {
    const val SIZE = 24
    private const val OUTLINE = 0xFF1B1B2A.toInt()

    data class Avatar(
        val id: String,
        val label: String,
        val female: Boolean,
        val palette: Map<Char, Int>,
        val extras: List<Accessory> = emptyList(),
    )

    /**
     * Drawn over the bust before the outline. Rows are indexed from the top; '.' keeps what is below.
     * Letters are palette keys: G glasses, P/p/Q cap, R/r bow, and the avatar's own hair (H, h) for beards.
     */
    enum class Accessory(val rows: Map<Int, String>) {
        GLASSES(
            mapOf(
                8 to "......GGGG....GGGG......",
                9 to "....GGG..GGGGGG..GGG....",
                10 to "......G..G....G..G......",
                11 to "......GGGG....GGGG......",
            ),
        ),
        CAP(
            mapOf(
                1 to "........PPPPPPPP........",
                2 to "......PPPPPPPPPPPP......",
                3 to ".....PPPPPQQPPPPPPP.....",
                4 to "....PPPPPPPPPPPPPPPP....",
                5 to "...pppppppppppppppppp...",
            ),
        ),
        BEARD(
            mapOf(
                11 to "..........HHHH..........",
                12 to "....HHHHHHH..HHHHHHh....",
                13 to ".....HHHHHHHHHHHHHh.....",
                14 to "......hHHHHHHHHHhh......",
                15 to ".........hHHHHh.........",
            ),
        ),
        BOW(
            mapOf(
                1 to "...............RR.RR....",
                2 to "...............RRrRR....",
                3 to "...............RR.RR....",
            ),
        ),
    }

    // H hair, h hair shadow, L hair shine, S skin, s skin shadow, B blush, E eye, W eye shine,
    // M mouth, C outfit, c outfit shadow, K outfit detail.
    private val MALE = listOf(
        "........................",
        "........................",
        "......HHLLHHHHHHHH......",
        ".....HHLLLHHHHHHHHH.....",
        "....HHHLLHHHHHHHHHHh....",
        "....HHHHHHHHHHHHHHHh....",
        "....HHSSHHHSSSHHSSHh....",
        "....HSSSSSSSSSSSSSSh....",
        "....HSSSSSSSSSSSSSSs....",
        "....SSSWESSSSSSWESSs....",
        "...sSSSEESSSSSSEESSss...",
        "...sSSSSSSSSSSSSSSSss...",
        "....SBBSSSSMMSSSSBBs....",
        ".....SSSSSSSSSSSSSs.....",
        "......sSSSSSSSSSss......",
        "..........ssss..........",
        "......CCCCssssCCcc......",
        "....CCCCCCKKKKCCCCcc....",
        "...CCCCCCCCKKCCCCCCcc...",
        "..CCCCCCCCCKKCCCCCCCcc..",
        "..CCCCCCCCCKKCCCCCCCcc..",
        "..CCCCCCCCCKKCCCCCCCcc..",
        "..CCCCCCCCCKKCCCCCCCcc..",
        "..CCCCCCCCCKKCCCCCCCcc..",
    )

    private val FEMALE = listOf(
        "........................",
        "........................",
        ".......HHLLHHHHHH.......",
        ".....HHHLLLHHHHHHHh.....",
        "....HHHLLHHHHHHHHHHh....",
        "...HHHHHHHHHHHHHHHHhh...",
        "...HHHHSSHHHSSHHHHHhh...",
        "...HHSSSSSSSSSSSSSHhh...",
        "...HHSSSSSSSSSSSSSShh...",
        "...HHSSWESSSSSSWESShh...",
        "...HHSSEESSSSSSEESShh...",
        "...HHSSSSSSSSSSSSSShh...",
        "...HHSBBSSSSMMSSSBBhh...",
        "...HHHSSSSSSSSSSSShhh...",
        "...HHHHsSSSSSSSSshhhh...",
        "...HHHH...ssss...hhhh...",
        "...HHHHCCCssssCCChhhh...",
        "..HHHHCCCCCCCCCCCChhhh..",
        "..HHHCCCCCCCCCCCCCChhh..",
        "..HHCCCCCCCCCCCCCCCChh..",
        "..CCCCCCCCCCCCCCCCCCcc..",
        "..CCCCCCCCCCCCCCCCCCcc..",
        "..CCCCCCCCCCCCCCCCCCcc..",
        "..CCCCCCCCCCCCCCCCCCcc..",
    )

    /** Accessory colours: glasses frame, cap (main, brim, badge) and bow (main, knot). */
    data class Extras(
        val glasses: Long = 0xFF1B1B2A,
        val cap: Long = 0xFFF0506E,
        val capShade: Long = 0xFFA82C45,
        val badge: Long = 0xFFFFFFFF,
        val bow: Long = 0xFFF0506E,
        val bowKnot: Long = 0xFFA82C45,
    )

    fun palette(
        skin: Long, skinShade: Long, hair: Long, hairShade: Long, hairShine: Long,
        outfit: Long, outfitShade: Long, detail: Long, extras: Extras = Extras(),
    ): Map<Char, Int> = mapOf(
        'S' to skin, 's' to skinShade, 'B' to 0xFFF08A8A, 'E' to 0xFF1B1B2A, 'W' to 0xFFFFFFFF, 'M' to 0xFFA8484F,
        'H' to hair, 'h' to hairShade, 'L' to hairShine, 'C' to outfit, 'c' to outfitShade, 'K' to detail,
        'G' to extras.glasses, 'P' to extras.cap, 'p' to extras.capShade, 'Q' to extras.badge,
        'R' to extras.bow, 'r' to extras.bowKnot,
    ).mapValues { it.value.toInt() }

    val all: List<Avatar> = listOf(
        Avatar("m0", "Brown hair", false, palette(0xFFF6C7A0, 0xFFD99A78, 0xFF5A3A2A, 0xFF3B2419, 0xFF8A5C3C, 0xFF4D8BF0, 0xFF2F5AB8, 0xFFE8EAED)),
        Avatar("m1", "Black hair", false, palette(0xFFE8B48A, 0xFFC08260, 0xFF2A2A35, 0xFF17171F, 0xFF4A4A5C, 0xFFB5E853, 0xFF6C9A2A, 0xFF1B1B2A)),
        Avatar("m2", "Dark hair", false, palette(0xFFA8704C, 0xFF83523A, 0xFF1D1A1A, 0xFF0E0C0C, 0xFF3A3333, 0xFFF5B82E, 0xFFB77A12, 0xFFFFFFFF)),
        Avatar("m3", "Blond hair", false, palette(0xFFFFD9BD, 0xFFE5AD8F, 0xFFF0C45A, 0xFFC08A2C, 0xFFFFF0A0, 0xFFF0506E, 0xFFA82C45, 0xFFFFFFFF)),
        Avatar("f0", "Auburn hair", true, palette(0xFFF6C7A0, 0xFFD99A78, 0xFFA0522D, 0xFF6E3518, 0xFFD07A48, 0xFFB57BFF, 0xFF7A49C6, 0xFFFFFFFF)),
        Avatar("f1", "Blond hair", true, palette(0xFFFFD9BD, 0xFFE5AD8F, 0xFFF2C35C, 0xFFC08A2C, 0xFFFFF0A0, 0xFF5B9BFF, 0xFF2F5AB8, 0xFFFFFFFF)),
        Avatar("f2", "Black hair", true, palette(0xFFA8704C, 0xFF83523A, 0xFF1D1A1A, 0xFF0E0C0C, 0xFF4A3A3A, 0xFFF0506E, 0xFFA82C45, 0xFFFFFFFF)),
        Avatar("f3", "Pink hair", true, palette(0xFFE8B48A, 0xFFC08260, 0xFFE26AB0, 0xFFA83A7C, 0xFFFFA6D6, 0xFF53D0A0, 0xFF2A8A66, 0xFFFFFFFF)),
    )

    fun byId(id: String?): Avatar? = all.firstOrNull { it.id == id }

    /** The avatar as SIZE×SIZE ARGB pixels (transparent background). */
    fun render(avatar: Avatar): IntArray {
        val template = if (avatar.female) FEMALE else MALE
        val fill = IntArray(SIZE * SIZE)
        for ((y, row) in template.withIndex()) for ((x, ch) in row.withIndex()) {
            if (ch != '.') fill[y * SIZE + x] = avatar.palette.getValue(ch)
        }
        for (extra in avatar.extras) for ((y, row) in extra.rows) for ((x, ch) in row.withIndex()) {
            if (ch != '.') fill[y * SIZE + x] = avatar.palette.getValue(ch)
        }
        val out = fill.copyOf()
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            if (fill[y * SIZE + x] != 0) continue
            val touches = listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).any { (nx, ny) ->
                nx in 0 until SIZE && ny in 0 until SIZE && fill[ny * SIZE + nx] != 0
            }
            if (touches) out[y * SIZE + x] = OUTLINE
        }
        return out
    }
}
