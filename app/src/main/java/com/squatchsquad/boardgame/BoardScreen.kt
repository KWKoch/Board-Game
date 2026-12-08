package com.squatchsquad.boardgame

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
private val PANEL = Color(0xE61B1F2A)
private val GOLD = Color(0xFFE8C547)
private val CREAM = Color(0xFFF4F1E8)

private const val START_ZOOM = 1.3f
private const val MIN_ZOOM = 0.7f
private const val MAX_ZOOM = 4f

@Composable
fun BoardScreen(civName: String, onBack: () -> Unit) {
    var seed by remember { mutableStateOf(System.nanoTime()) }
    val game = remember(seed) { GameState(seed, civName) }
    var zoom by remember { mutableStateOf(START_ZOOM) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var showTrade by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(BG)) {
        // The board fills the whole screen. Pinch to zoom, drag to pan, double-tap to reset.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, panChange, zoomChange, _ ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val newZoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
                        val ratio = newZoom / zoom
                        val cx = w / 2f + pan.x
                        val cy = h * 0.46f + pan.y
                        val ncx = centroid.x - (centroid.x - cx) * ratio + panChange.x
                        val ncy = centroid.y - (centroid.y - cy) * ratio + panChange.y
                        val px = (ncx - w / 2f).coerceIn(-0.6f * w * newZoom, 0.6f * w * newZoom)
                        val py = (ncy - h * 0.46f).coerceIn(-0.5f * w * newZoom, 0.5f * w * newZoom)
                        zoom = newZoom
                        pan = Offset(px, py)
                    }
                }
                .pointerInput(game) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoom = START_ZOOM
                            pan = Offset.Zero
                        },
                        onTap = { off ->
                            val lay = boardLayout(size.width.toFloat(), size.height.toFloat(), zoom, pan)
                            game.onTap(off, lay)
                        }
                    )
                }
        ) {
            val lay = boardLayout(size.width, size.height, zoom, pan)
            drawGame(game, lay)
        }

        // Banner ad slot sits at the very top, with the HUD directly under it.
        Column(modifier = Modifier.align(Alignment.TopCenter)) {
            BannerPlaceholder()
            TopBar(game, modifier = Modifier)
        }

        // Bottom panel: resources, actions, log.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(PANEL)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ResourceRow(game)
            Controls(game, onTrade = { showTrade = true }, onNewBoard = {
                seed = System.nanoTime()
                zoom = START_ZOOM
                pan = Offset.Zero
            }, onBack = onBack)
            LogView(game)
        }

        if (showTrade) TradeDialog(game, onDismiss = { showTrade = false })
    }
}

@Composable
private fun TopBar(game: GameState, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PANEL)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Every player: pop on the left, resource counts on the right.
        for (p in game.players) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val extra = if (p.queued > 0) " +${p.queued}" else ""
                Text(
                    "${p.name} ${p.pop}/$WIN_POP$extra",
                    color = p.color,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (r in Resource.values()) {
                        val color = Terrain.values().first { it.resource == r }.top
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(9.dp).background(color))
                            Text(
                                " ${p.res[r.ordinal]}",
                                color = CREAM,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        Text(buildLabel(), color = Color(0xFF8A90A3), fontSize = 9.sp)
    }
}

@Composable
private fun ResourceRow(game: GameState) {
    @Suppress("UNUSED_VARIABLE")
    val t = game.tick
    val res = game.players[0].res
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (r in Resource.values()) {
            val color = Terrain.values().first { it.resource == r }.top
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(14.dp).background(color))
                Text(
                    " ${r.label} ${res[r.ordinal]}",
                    color = CREAM,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LogView(game: GameState) {
    @Suppress("UNUSED_VARIABLE")
    val t = game.tick
    for (line in game.logLines.take(2)) {
        Text(line, color = CREAM, fontSize = 11.sp)
    }
}

@Composable
fun SmallButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = ButtonDefaults.ContentPadding.let { PaddingValues(horizontal = 12.dp, vertical = 6.dp) }
    ) {
        Text(label, fontSize = 13.sp)
    }
}

@Composable
private fun Controls(game: GameState, onTrade: () -> Unit, onNewBoard: () -> Unit, onBack: () -> Unit) {
    @Suppress("UNUSED_VARIABLE")
    val t = game.tick
    val gap = Arrangement.spacedBy(8.dp)
    when (game.phase) {
        Phase.SETUP -> {
            val placed = game.owner.count { it == 0 }
            Text("Tap a gold ring to place village ${placed + 1} of 2", color = GOLD, fontSize = 14.sp)
        }
        Phase.ROLL -> {
            SmallButton("Roll dice") { game.humanRoll() }
        }
        Phase.ACTION -> {
            Text("Last roll: ${game.lastRoll}", color = GOLD, fontSize = 13.sp)
            Row(horizontalArrangement = gap) {
                SmallButton(if (game.mode == Mode.BUILD) "Cancel" else "Build village") { game.toggleMode(Mode.BUILD) }
                SmallButton(if (game.mode == Mode.UPGRADE) "Cancel" else "Upgrade") { game.toggleMode(Mode.UPGRADE) }
                SmallButton("Trade") { onTrade() }
                SmallButton("End turn") { game.endTurn() }
            }
            if (game.mode == Mode.BUILD) {
                Text(
                    "Village: 1 each of Wood, Stone, Fish, Hides. Tap a ring.",
                    color = CREAM,
                    fontSize = 11.sp
                )
            }
            if (game.mode == Mode.UPGRADE) {
                Text(
                    "City: 2 each of Fish, Hides, Flint. Tap one of your villages.",
                    color = CREAM,
                    fontSize = 11.sp
                )
            }
        }
        Phase.OVER -> {
            val w = game.players[game.winner]
            Text("${w.name} wins!", color = w.color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
    Row(horizontalArrangement = gap, modifier = Modifier.padding(top = 4.dp)) {
        SmallButton("New game") { onNewBoard() }
        SmallButton("Back") { onBack() }
    }
}

private fun DrawScope.drawGame(game: GameState, lay: BoardLayout) {
    // Reading tick inside the draw block makes the canvas redraw on every change.
    @Suppress("UNUSED_VARIABLE")
    val t = game.tick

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
