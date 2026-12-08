package com.squatchsquad.boardgame

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BG = Color(0xFF1B1F2A)
private val GOLD = Color(0xFFE8C547)
private val CREAM = Color(0xFFF4F1E8)

@Composable
fun BoardScreen(civName: String, onBack: () -> Unit) {
    var seed by remember { mutableStateOf(System.nanoTime()) }
    val game = remember(seed) { GameState(seed, civName) }
    // Reading tick subscribes this screen to game changes.
    val tick = game.tick

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BG)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (p in game.players) {
            val extra = if (p.queued > 0) " (+${p.queued} next turn)" else ""
            Text(
                "${p.name}: ${p.pop}/$WIN_POP pop$extra",
                color = p.color,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .pointerInput(game) {
                    detectTapGestures { off ->
                        game.onTap(off, size.width.toFloat(), size.height.toFloat())
                    }
                }
        ) {
            drawGame(game)
        }

        ResourceRow(game, tick)
        Controls(game, onNewBoard = { seed = System.nanoTime() }, onBack = onBack)

        Column(modifier = Modifier.padding(top = 8.dp)) {
            for (line in game.logLines) {
                Text(line, color = CREAM, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ResourceRow(game: GameState, @Suppress("UNUSED_PARAMETER") tick: Int) {
    val res = game.players[0].res
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (r in Resource.values()) {
            val color = Terrain.values().first { it.resource == r }.top
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(18.dp).background(color))
                Text("${res[r.ordinal]}", color = CREAM, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(r.label, color = CREAM, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun Controls(game: GameState, onNewBoard: () -> Unit, onBack: () -> Unit) {
    val gap = Arrangement.spacedBy(8.dp)
    when (game.phase) {
        Phase.SETUP -> {
            val placed = game.owner.count { it == 0 }
            Text("Tap a gold ring to place village ${placed + 1} of 2", color = GOLD, fontSize = 14.sp)
        }
        Phase.ROLL -> {
            Button(onClick = { game.humanRoll() }) { Text("Roll dice") }
        }
        Phase.ACTION -> {
            Text("Last roll: ${game.lastRoll}", color = GOLD, fontSize = 14.sp)
            Row(horizontalArrangement = gap) {
                Button(onClick = { game.toggleMode(Mode.BUILD) }) {
                    Text(if (game.mode == Mode.BUILD) "Cancel" else "Build village")
                }
                Button(onClick = { game.toggleMode(Mode.UPGRADE) }) {
                    Text(if (game.mode == Mode.UPGRADE) "Cancel" else "Upgrade")
                }
                Button(onClick = { game.endTurn() }) { Text("End turn") }
            }
            if (game.mode == Mode.BUILD) {
                Text(
                    "Village: 1 each of Wood, Stone, Fish, Hides. Tap a ring.",
                    color = CREAM,
                    fontSize = 12.sp
                )
            }
            if (game.mode == Mode.UPGRADE) {
                Text(
                    "City: 2 each of Fish, Hides, Flint. Tap one of your villages.",
                    color = CREAM,
                    fontSize = 12.sp
                )
            }
        }
        Phase.OVER -> {
            val w = game.players[game.winner]
            Text("${w.name} wins!", color = w.color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
    Row(horizontalArrangement = gap, modifier = Modifier.padding(top = 8.dp)) {
        Button(onClick = onNewBoard) { Text("New game") }
        Button(onClick = onBack) { Text("Back") }
    }
}

private fun DrawScope.drawGame(game: GameState) {
    // Reading tick inside the draw block makes the canvas redraw on every change.
    @Suppress("UNUSED_VARIABLE")
    val t = game.tick

    val lay = boardLayout(size.width, size.height)
    val s = lay.s
    val depth = s * 0.28f

    val ordered = game.board.indices.sortedWith(compareBy({ game.board[it].r }, { game.board[it].q }))
    for (i in ordered) {
        val h = game.board[i]
        val ux = Math.sqrt(3.0).toFloat() * (h.q + h.r / 2f)
        val uy = 1.5f * h.r
        drawHex(lay.x(ux), lay.y(uy), s, depth, h, i)
    }

    // Buildings, back to front.
    val built = game.geo.vertices.filter { game.owner[it.id] >= 0 }.sortedBy { it.y }
    for (v in built) {
        val color = game.players[game.owner[v.id]].color
        drawBuilding(Offset(lay.x(v.x), lay.y(v.y)), game.level[v.id], color, s)
    }

    // Tap targets for whatever the player can do right now.
    for (id in game.validSpots()) {
        val v = game.geo.vertices[id]
        val c = Offset(lay.x(v.x), lay.y(v.y))
        drawCircle(Color(0x55E8C547), radius = s * 0.22f, center = c)
        drawCircle(GOLD, radius = s * 0.22f, center = c, style = Stroke(width = 4f))
    }
}

private fun corner(cx: Float, cy: Float, s: Float, i: Int): Offset {
    val a = (PI / 180.0 * (30.0 + 60.0 * i)).toFloat()
    return Offset(cx + s * cos(a), cy + s * sin(a) * TILT)
}

private fun DrawScope.drawHex(cx: Float, cy: Float, s: Float, depth: Float, h: Hex, idx: Int) {
    val pts = List(6) { corner(cx, cy, s, it) }

    for (i in 0..2) {
        val a = pts[i]
        val b = pts[i + 1]
        val wall = Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(b.x, b.y + depth)
            lineTo(a.x, a.y + depth)
            close()
        }
        drawPath(wall, h.terrain.side)
    }

    val top = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1..5) lineTo(pts[i].x, pts[i].y)
        close()
    }
    drawPath(top, h.terrain.top)
    drawPath(top, Color(0x55000000), style = Stroke(width = 2f))

    drawTerrainArt(h.terrain, cx, cy, s, idx)

    val r = s * 0.30f
    val center = Offset(cx, cy)
    drawCircle(Color(0xFFF1E6C8), radius = r, center = center)
    drawCircle(Color(0x66000000), radius = r, center = center, style = Stroke(width = 2f))

    val hot = h.token == 6 || h.token == 8
    val paint = Paint().apply {
        isAntiAlias = true
        textAlign = Paint.Align.CENTER
        textSize = r * 1.15f
        typeface = Typeface.DEFAULT_BOLD
        color = if (hot) 0xFFB3261E.toInt() else 0xFF222222.toInt()
    }
    drawContext.canvas.nativeCanvas.drawText(
        h.token.toString(),
        center.x,
        center.y + paint.textSize * 0.35f,
        paint
    )
}
