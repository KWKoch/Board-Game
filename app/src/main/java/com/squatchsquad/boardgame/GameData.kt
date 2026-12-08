package com.squatchsquad.boardgame

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

enum class Resource(val label: String) {
    WOOD("Wood"), STONE("Stone"), FISH("Fish"), HIDES("Hides"), FLINT("Flint")
}

enum class Terrain(val label: String, val resource: Resource, val top: Color, val side: Color) {
    FOREST("Forest", Resource.WOOD, Color(0xFF3F7D3A), Color(0xFF2B5A28)),
    HILLS("Rocky Hills", Resource.STONE, Color(0xFF8C8F96), Color(0xFF63666C)),
    LAKE("Lake", Resource.FISH, Color(0xFF3E87C7), Color(0xFF2B6396)),
    GRASS("Hunting Grounds", Resource.HIDES, Color(0xFFC9B35E), Color(0xFF9A8940)),
    FLINT("Flint Ridge", Resource.FLINT, Color(0xFF5C4A6E), Color(0xFF42344F))
}

data class Hex(val q: Int, val r: Int, val terrain: Terrain, val token: Int)

data class Civilization(
    val name: String,
    val advantage: String,
    val drawback: String,
    val unlocked: Boolean
)

val CIVILIZATIONS = listOf(
    Civilization(
        "Riverfolk",
        "Trade Fish with the bank at 3:1 instead of 4:1.",
        "Walls cost 1 extra Stone.",
        true
    ),
    Civilization(
        "Highland Clans",
        "Walls cost 1 less Stone and walled villages ignore raider cards.",
        "Fish baby boom cards give you half the pop.",
        false
    ),
    Civilization(
        "Forest Hunters",
        "Your first 3 Paths are free.",
        "Bank trades cost 5:1 except Hides and Wood.",
        false
    ),
    Civilization(
        "Flint Knappers",
        "City upgrades cost 1 less Flint.",
        "Villages cost 1 extra Hide.",
        false
    )
)

// Board of 19 hexes, radius 2, axial coordinates.
private fun hexCoords(): List<Pair<Int, Int>> {
    val out = ArrayList<Pair<Int, Int>>()
    for (r in -2..2) {
        for (q in -2..2) {
            val s = -q - r
            if (s in -2..2) out.add(Pair(q, r))
        }
    }
    return out
}

private val NEIGHBORS = listOf(
    Pair(1, 0), Pair(1, -1), Pair(0, -1), Pair(-1, 0), Pair(-1, 1), Pair(0, 1)
)

private fun touches(a: Pair<Int, Int>, b: Pair<Int, Int>): Boolean {
    val dq = b.first - a.first
    val dr = b.second - a.second
    return NEIGHBORS.any { it.first == dq && it.second == dr }
}

// Token set from the design: one 2, one 12, two each of 4/5/9/10, three each of 6/8, three 7s.
private val TOKENS = listOf(2, 12, 4, 4, 5, 5, 9, 9, 10, 10, 6, 6, 6, 8, 8, 8, 7, 7, 7)

// Four each of forest, hills, lake, grass and three flint ridges.
private val TERRAINS: List<Terrain> =
    List(4) { Terrain.FOREST } + List(4) { Terrain.HILLS } + List(4) { Terrain.LAKE } +
        List(4) { Terrain.GRASS } + List(3) { Terrain.FLINT }

fun buildBoard(seed: Long): List<Hex> {
    val rng = Random(seed)
    val coords = hexCoords()
    var tokens: List<Int>
    // Reshuffle until no two 7s touch.
    while (true) {
        tokens = TOKENS.shuffled(rng)
        val sevens = coords.filterIndexed { i, _ -> tokens[i] == 7 }
        var ok = true
        for (i in sevens.indices) {
            for (j in i + 1 until sevens.size) {
                if (touches(sevens[i], sevens[j])) ok = false
            }
        }
        if (ok) break
    }
    val terrains = TERRAINS.shuffled(rng)
    return coords.mapIndexed { i, c -> Hex(c.first, c.second, terrains[i], tokens[i]) }
}
