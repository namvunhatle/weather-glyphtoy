package com.weatherglyph.toy.core

import kotlin.math.abs

/**
 * The 13x13 drawing of the Phone (4a) Pro, as approved: one still view, the weather above the temperature, or
 * with "Weather picture: Off" the temperature alone. In a drawing '#' is full, 'o' 0.6 and '+' 0.35.
 */
internal object SmallRenderer {
    const val SIZE = 13

    /** Lit dots in each row. */
    private val W = intArrayOf(5, 9, 11, 11, 13, 13, 13, 13, 13, 11, 11, 9, 5)

    fun inCircle(x: Int, y: Int) = y in 0 until SIZE && abs(x - 6) <= (W[y] - 1) / 2

    /** Rows 0 to 5. Row 6 stays empty above the temperature. */
    private fun icon(c: Condition) = when (c) {
        Condition.CLEAR -> listOf(
            "......o......", "....o...o....", ".....###.....", "...o.###.o...", ".....###.....", "....o...o....",
        )
        Condition.NIGHT -> listOf(
            ".....##......", "....##...o...", "....##.......", "....###..#...", ".....####....", "......##.....",
        )
        Condition.PARTLY -> listOf(
            ".......oo....", "......oooo...", "...###.ooo...", "..#####.oo...", ".########....", ".########....",
        )
        Condition.PARTLY_NIGHT -> listOf(
            ".......oo....", "......oo.....", "...###.oo....", "..#####.ooo..", ".########....", ".########....",
        )
        Condition.CLOUDY -> listOf(
            ".............", ".....###.....", "...######....", "..#########..", "..#########..", ".............",
        )
        Condition.OVERCAST -> listOf(
            "......+++....", ".....+++++...", "...###.++++..", "..#####.+++..", ".########.++.", ".########....",
        )
        Condition.RAIN -> listOf(
            ".....###.....", "...######....", "..#########..", "..#########..", "....o..o..o..", "...o..o..o...",
        )
        Condition.STORM -> listOf(
            ".....oo......", "...ooo.#.o...", "..ooo.#.ooo..", "..oo.###.oo..", ".......#.....", "......#......",
        )
        Condition.SNOW -> listOf(
            ".....###.....", "...######....", "..#########..", "..#########..", "...#...#.....", ".....#...#...",
        )
        Condition.SLEET -> listOf(
            ".....###.....", "...######....", "..#########..", "..#########..", "....o..o.....", "...o..o..#...",
        )
        Condition.FOG -> listOf(
            ".............", "...oooooo....", ".............", "..#########..", ".............", "....oooooo...",
        )
        Condition.WINDY -> listOf(
            "......##.....", "........#....", "..######.....", ".............", ".########....", ".........#...",
        )
        Condition.HOT -> listOf(
            "......#......", "..o..###..o..", "....#####....", "..o.#####.o..", "....#####....", "..o..###..o..",
        )
        Condition.COLD -> listOf(
            "......#......", "...#..#..#...", "....#.#.#....", "..#########..", "....#.#.#....", "...#..#..#...",
        )
    }

    /** 5 rows, under the icon. */
    private val SMALL = mapOf(
        '0' to listOf("###", "#.#", "#.#", "#.#", "###"),
        '1' to listOf(".#", "##", ".#", ".#", ".#"),
        '2' to listOf("###", "..#", "###", "#..", "###"),
        '3' to listOf("###", "..#", "###", "..#", "###"),
        '4' to listOf("#.#", "#.#", "###", "..#", "..#"),
        '5' to listOf("###", "#..", "###", "..#", "###"),
        '6' to listOf("###", "#..", "###", "#.#", "###"),
        '7' to listOf("###", "..#", "..#", ".#.", ".#."),
        '8' to listOf("###", "#.#", "###", "#.#", "###"),
        '9' to listOf("###", "#.#", "###", "..#", "###"),
        '-' to listOf("..", "..", "##", "..", ".."),
    )

    /** 9 rows, for one or two characters alone. */
    private val LARGE = mapOf(
        '0' to listOf(".###.", "#...#", "#...#", "#..##", "#.#.#", "##..#", "#...#", "#...#", ".###."),
        '1' to listOf("..#..", ".##..", "#.#..", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"),
        '2' to listOf(".###.", "#...#", "....#", "....#", "...#.", "..#..", ".#...", "#....", "#####"),
        '3' to listOf(".###.", "#...#", "#...#", "....#", "..##.", "....#", "#...#", "#...#", ".###."),
        '4' to listOf("...#.", "..##.", "..##.", ".#.#.", ".#.#.", "#..#.", "#####", "...#.", "...#."),
        '5' to listOf("#####", "#....", "#....", "####.", "....#", "....#", "#...#", "#...#", ".###."),
        '6' to listOf("..##.", ".#...", "#....", "#....", "####.", "#...#", "#...#", "#...#", ".###."),
        '7' to listOf("#####", "....#", "....#", "...#.", "...#.", "..#..", "..#..", ".#...", ".#..."),
        '8' to listOf(".###.", "#...#", "#...#", "#...#", ".###.", "#...#", "#...#", "#...#", ".###."),
        '9' to listOf(".###.", "#...#", "#...#", "#...#", ".####", "....#", "....#", "...#.", ".##.."),
    )

    /** 7 rows, for three characters alone. */
    private val TALL = mapOf(
        '0' to listOf("###", "#.#", "#.#", "#.#", "#.#", "#.#", "###"),
        '1' to listOf(".#.", "##.", ".#.", ".#.", ".#.", ".#.", "###"),
        '2' to listOf("###", "..#", "..#", "###", "#..", "#..", "###"),
        '3' to listOf("###", "..#", "..#", "###", "..#", "..#", "###"),
        '4' to listOf("#.#", "#.#", "#.#", "###", "..#", "..#", "..#"),
        '5' to listOf("###", "#..", "#..", "###", "..#", "..#", "###"),
        '6' to listOf("###", "#..", "#..", "###", "#.#", "#.#", "###"),
        '7' to listOf("###", "..#", "..#", "..#", ".#.", ".#.", ".#."),
        '8' to listOf("###", "#.#", "#.#", "###", "#.#", "#.#", "###"),
        '9' to listOf("###", "#.#", "#.#", "###", "..#", "..#", "###"),
        '-' to listOf("...", "...", "...", "###", "...", "...", "..."),
    )

    /** 169 values in 0..1, row by row. [weather] is null while there is no reading yet. */
    fun frame(weather: Weather?, picture: Boolean): FloatArray {
        val b = FloatArray(SIZE * SIZE)

        fun put(glyph: List<String>, x: Int, y: Int) {
            glyph.forEachIndexed { j, row ->
                row.forEachIndexed { i, c ->
                    val value = when (c) {
                        '#' -> 1f
                        'o' -> 0.6f
                        '+' -> 0.35f
                        else -> return@forEachIndexed
                    }
                    if (inCircle(x + i, y + j)) b[(y + j) * SIZE + x + i] = value
                }
            }
        }

        if (weather == null) {
            // Quiet dashes where two digits would be, and with a picture the degree dot after them.
            if (picture) {
                put(listOf("ooo.ooo"), 3, 9)
                put(listOf("o"), 11, 7)
            } else {
                put(listOf("ooo"), 2, 6)
                put(listOf("ooo"), 8, 6)
            }
            return b
        }

        val text = weather.temp.toString()
        when {
            picture -> {
                put(icon(weather.condition), 0, 0)
                val width = text.sumOf { SMALL.getValue(it)[0].length + 1 } - 1
                // Three characters end in the same column as two wide ones.
                var x = if (width <= 7) (SIZE - width) / 2 else 11 - width
                for (c in text) {
                    put(SMALL.getValue(c), x, 7)
                    x += SMALL.getValue(c)[0].length + 1
                }
                put(listOf("o"), x, 7)
            }
            text.length == 1 -> put(LARGE.getValue(text[0]), 4, 2)
            text.length == 2 && text[0] == '-' -> {
                put(listOf("##"), 2, 6)
                put(LARGE.getValue(text[1]), 5, 2)
            }
            text.length == 2 -> text.forEachIndexed { i, c -> put(LARGE.getValue(c), 1 + 6 * i, 2) }
            else -> text.forEachIndexed { i, c -> put(TALL.getValue(c), 1 + 4 * i, 3) }
        }
        return b
    }
}
