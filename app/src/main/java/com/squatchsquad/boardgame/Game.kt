package com.squatchsquad.boardgame

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

const val WIN_POP = 100
const val MAX_SETTLEMENTS = 7
const val VILLAGE_POP = 5
const val CITY_POP = 10

// Index order matches Resource.ordinal: Wood, Stone, Fish, Hides, Flint.
val VILLAGE_COST = intArrayOf(1, 1, 1, 1, 0)
val CITY_COST = intArrayOf(0, 0, 2, 2, 2)

private val SETUP_ORDER = intArrayOf(0, 1, 2, 2, 1, 0)

// An AI player's standing offer to the human: they give 1 of `give` for 1 of `want`.
class Offer(val from: Int, val give: Int, val want: Int)

enum class Phase { SETUP, ROLL, ACTION, OVER }
enum class Mode { NONE, BUILD, UPGRADE }

class Vtx(val id: Int, val x: Float, val y: Float) {
    val hexes = ArrayList<Int>()
    val nbrs = ArrayList<Int>()
}

// Shared corner points of the hex grid, in unit hex space (hex radius = 1).
class Geometry(hexes: List<Hex>) {
    val vertices = ArrayList<Vtx>()

    init {
        val index = HashMap<Pair<Int, Int>, Int>()
        fun vid(x: Float, y: Float): Int {
            val key = Pair((x * 100f).roundToInt(), (y * 100f).roundToInt())
            val found = index[key]
            if (found != null) return found
            vertices.add(Vtx(vertices.size, x, y))
            index[key] = vertices.size - 1
            return vertices.size - 1
        }
        hexes.forEachIndexed { hi, h ->
            val hx = sqrt(3f) * (h.q + h.r / 2f)
            val hy = 1.5f * h.r
            val ids = IntArray(6) { i ->
                val a = (PI / 180.0 * (30.0 + 60.0 * i)).toFloat()
                vid(hx + cos(a), hy + sin(a))
            }
            for (i in 0..5) {
                val v = vertices[ids[i]]
                if (!v.hexes.contains(hi)) v.hexes.add(hi)
                val other = ids[(i + 1) % 6]
                if (!v.nbrs.contains(other)) v.nbrs.add(other)
                val vo = vertices[other]
                if (!vo.nbrs.contains(ids[i])) vo.nbrs.add(ids[i])
            }
        }
    }
}

class BoardLayout(val s: Float, val ox: Float, val oy: Float) {
    fun x(ux: Float): Float = ox + s * ux
    fun y(uy: Float): Float = oy + s * uy * TILT
}

// zoom 1 fits the board to the screen width; pan moves the board center from the screen center.
fun boardLayout(w: Float, h: Float, zoom: Float, pan: Offset): BoardLayout {
    val s = w * 0.98f / (sqrt(3f) * 5f) * zoom
    val depth = s * 0.28f
    return BoardLayout(s, w / 2f + pan.x, h * 0.46f + pan.y - depth / 2f)
}

class Player(val name: String, val color: Color, val human: Boolean) {
    // Observable state so the HUD refreshes whenever these change.
    val res = mutableStateListOf(0, 0, 0, 0, 0)
    var pop by mutableStateOf(0)
    var queued by mutableStateOf(0)
}

class GameState(seed: Long, civName: String) {
    val board: List<Hex> = buildBoard(seed)
    val geo = Geometry(board)
    val players: List<Player>

    val owner = IntArray(geo.vertices.size) { -1 }
    val level = IntArray(geo.vertices.size)

    var phase by mutableStateOf(Phase.SETUP)
    var mode by mutableStateOf(Mode.NONE)
    var setupStep by mutableStateOf(0)
    var tick by mutableStateOf(0)
    var lastRoll by mutableStateOf(0)
    var winner by mutableStateOf(-1)
    val logLines = mutableStateListOf<String>()
    var offers by mutableStateOf(listOf<Offer>())

    private val rng = Random(seed xor 0x5DEECE66DL)

    init {
        val others = CIVILIZATIONS.map { it.name }.filter { it != civName }.shuffled(rng)
        players = listOf(
            Player(civName, Color(0xFFE8C547), true),
            Player(others[0], Color(0xFFD9534F), false),
            Player(others[1], Color(0xFF5BC0DE), false)
        )
        log("Place your first village.")
        advanceSetup()
    }

    private fun log(s: String) {
        logLines.add(0, s)
        while (logLines.size > 6) logLines.removeAt(logLines.size - 1)
    }

    // ---- helpers ----

    private fun pip(token: Int): Int = 6 - abs(7 - token)

    private fun spotPips(v: Int): Int = geo.vertices[v].hexes.sumOf { pip(board[it].token) }

    private fun legalSpot(v: Int): Boolean =
        owner[v] == -1 && geo.vertices[v].nbrs.none { owner[it] >= 0 }

    fun settlements(p: Int): Int = owner.count { it == p }

    fun canAfford(p: Int, cost: IntArray): Boolean {
        val r = players[p].res
        for (i in 0..4) if (r[i] < cost[i]) return false
        return true
    }

    private fun pay(p: Int, cost: IntArray) {
        val r = players[p].res
        for (i in 0..4) r[i] -= cost[i]
    }

    private fun bestSpot(): Int {
        var best = -1
        var bestScore = -1
        val order = geo.vertices.indices.shuffled(rng)
        for (v in order) {
            if (!legalSpot(v)) continue
            val sc = spotPips(v)
            if (sc > bestScore) {
                bestScore = sc
                best = v
            }
        }
        return best
    }

    private fun bestOwnVillage(p: Int): Int {
        var best = -1
        var bestScore = -1
        for (v in geo.vertices.indices) {
            if (owner[v] == p && level[v] == 1) {
                val sc = spotPips(v)
                if (sc > bestScore) {
                    bestScore = sc
                    best = v
                }
            }
        }
        return best
    }

    // ---- setup ----

    private fun placeVillage(p: Int, v: Int, immediate: Boolean) {
        owner[v] = p
        level[v] = 1
        if (immediate) players[p].pop += VILLAGE_POP else players[p].queued += VILLAGE_POP
    }

    private fun giveStartingResources(p: Int, v: Int) {
        for (hi in geo.vertices[v].hexes) {
            players[p].res[board[hi].terrain.resource.ordinal] += 1
        }
    }

    private fun humanVillagesPlaced(): Int = owner.count { it == 0 }

    private fun advanceSetup() {
        while (setupStep < SETUP_ORDER.size && SETUP_ORDER[setupStep] != 0) {
            val p = SETUP_ORDER[setupStep]
            val v = bestSpot()
            if (v >= 0) {
                placeVillage(p, v, true)
                if (setupStep >= 3) giveStartingResources(p, v)
            }
            setupStep++
        }
        if (setupStep >= SETUP_ORDER.size) {
            phase = Phase.ROLL
            log("Setup done. Roll the dice.")
            startTurn(0)
            refreshOffers()
        } else if (humanVillagesPlaced() == 1) {
            log("Place your second village.")
        }
    }

    // ---- turns ----

    private fun startTurn(p: Int) {
        val pl = players[p]
        pl.pop += pl.queued
        pl.queued = 0
        if (pl.pop >= WIN_POP && winner < 0) {
            winner = p
            phase = Phase.OVER
            log("${pl.name} reached $WIN_POP pop and wins.")
        }
    }

    private fun rollAndPay(p: Int) {
        val d = rng.nextInt(1, 7) + rng.nextInt(1, 7)
        lastRoll = d
        log("${players[p].name} rolled $d")
        if (d == 3 || d == 11) {
            log("Event card drawn (events are coming soon).")
            return
        }
        for (hi in board.indices) {
            val h = board[hi]
            if (h.token != d) continue
            for (v in geo.vertices) {
                if (!v.hexes.contains(hi)) continue
                val o = owner[v.id]
                if (o >= 0) players[o].res[h.terrain.resource.ordinal] += level[v.id]
            }
        }
    }

    fun humanRoll() {
        if (phase != Phase.ROLL) return
        rollAndPay(0)
        phase = Phase.ACTION
        mode = Mode.NONE
        tick++
    }

    fun toggleMode(m: Mode) {
        if (phase != Phase.ACTION) return
        mode = if (mode == m) Mode.NONE else m
        tick++
    }

    fun endTurn() {
        if (phase != Phase.ACTION) return
        mode = Mode.NONE
        for (i in 1..2) {
            startTurn(i)
            if (phase == Phase.OVER) {
                tick++
                return
            }
            rollAndPay(i)
            aiBuild(i)
        }
        startTurn(0)
        if (phase != Phase.OVER) phase = Phase.ROLL
        refreshOffers()
        tick++
    }

    private fun aiBuild(i: Int) {
        val p = players[i]
        for (n in 0 until 3) {
            if (canAfford(i, CITY_COST)) {
                val v = bestOwnVillage(i)
                if (v >= 0) {
                    pay(i, CITY_COST)
                    level[v] = 2
                    p.queued += CITY_POP
                    log("${p.name} upgraded a village to a city.")
                    continue
                }
            }
            if (canAfford(i, VILLAGE_COST) && settlements(i) < MAX_SETTLEMENTS) {
                val v = bestSpot()
                if (v >= 0) {
                    pay(i, VILLAGE_COST)
                    placeVillage(i, v, false)
                    log("${p.name} built a village.")
                    continue
                }
            }
            return
        }
    }

    // ---- trading ----

    // Bank rate for the human. Civilization drawbacks and perks live here.
    fun bankRate(giveRes: Int): Int {
        return when (players[0].name) {
            "Riverfolk" -> if (giveRes == Resource.FISH.ordinal) 3 else 4
            "Forest Hunters" ->
                if (giveRes == Resource.HIDES.ordinal || giveRes == Resource.WOOD.ordinal) 4 else 5
            else -> 4
        }
    }

    fun canBankTrade(giveRes: Int, getRes: Int): Boolean =
        phase == Phase.ACTION && giveRes != getRes && players[0].res[giveRes] >= bankRate(giveRes)

    fun bankTrade(giveRes: Int, getRes: Int) {
        if (!canBankTrade(giveRes, getRes)) return
        val rate = bankRate(giveRes)
        val r = players[0].res
        r[giveRes] = r[giveRes] - rate
        r[getRes] = r[getRes] + 1
        log("Bank trade: $rate ${Resource.values()[giveRes].label} for 1 ${Resource.values()[getRes].label}.")
        tick++
    }

    // Each AI offers 1-for-1: it gives what it has the most of and asks for what it has the least of.
    private fun makeOffer(i: Int): Offer? {
        val r = players[i].res
        var give = 0
        var want = 0
        for (k in 0..4) {
            if (r[k] > r[give]) give = k
            if (r[k] < r[want]) want = k
        }
        if (r[give] < 2 || give == want) return null
        return Offer(i, give, want)
    }

    private fun refreshOffers() {
        val list = ArrayList<Offer>()
        for (i in 1..2) makeOffer(i)?.let { list.add(it) }
        offers = list
    }

    fun canAccept(o: Offer): Boolean =
        phase == Phase.ACTION && players[0].res[o.want] >= 1 && players[o.from].res[o.give] >= 1

    fun acceptOffer(o: Offer) {
        if (!canAccept(o)) return
        val me = players[0].res
        val them = players[o.from].res
        them[o.give] = them[o.give] - 1
        me[o.give] = me[o.give] + 1
        me[o.want] = me[o.want] - 1
        them[o.want] = them[o.want] + 1
        log("Traded 1 ${Resource.values()[o.want].label} to ${players[o.from].name} for 1 ${Resource.values()[o.give].label}.")
        val rest = offers.filter { it.from != o.from }.toMutableList()
        makeOffer(o.from)?.let { rest.add(it) }
        offers = rest
        tick++
    }

    // ---- input ----

    fun validSpots(): List<Int> {
        val out = ArrayList<Int>()
        when (phase) {
            Phase.SETUP -> {
                if (setupStep < SETUP_ORDER.size && SETUP_ORDER[setupStep] == 0) {
                    for (v in geo.vertices.indices) if (legalSpot(v)) out.add(v)
                }
            }
            Phase.ACTION -> {
                if (mode == Mode.BUILD && canAfford(0, VILLAGE_COST) && settlements(0) < MAX_SETTLEMENTS) {
                    for (v in geo.vertices.indices) if (legalSpot(v)) out.add(v)
                } else if (mode == Mode.UPGRADE && canAfford(0, CITY_COST)) {
                    for (v in geo.vertices.indices) if (owner[v] == 0 && level[v] == 1) out.add(v)
                }
            }
            else -> {}
        }
        return out
    }

    fun onTap(off: Offset, lay: BoardLayout) {
        if (phase == Phase.OVER) return
        var best = -1
        var bd = lay.s * 0.55f
        for (v in validSpots()) {
            val vt = geo.vertices[v]
            val d = hypot(off.x - lay.x(vt.x), off.y - lay.y(vt.y))
            if (d < bd) {
                bd = d
                best = v
            }
        }
        if (best < 0) return

        if (phase == Phase.SETUP) {
            placeVillage(0, best, true)
            if (setupStep >= 3) giveStartingResources(0, best)
            setupStep++
            advanceSetup()
        } else if (phase == Phase.ACTION && mode == Mode.BUILD) {
            pay(0, VILLAGE_COST)
            placeVillage(0, best, false)
            log("You built a village. Its 5 pop counts next turn.")
            mode = Mode.NONE
        } else if (phase == Phase.ACTION && mode == Mode.UPGRADE) {
            pay(0, CITY_COST)
            level[best] = 2
            players[0].queued += CITY_POP
            log("You upgraded to a city. Its 10 pop counts next turn.")
            mode = Mode.NONE
        }
        tick++
    }
}
