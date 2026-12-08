package com.squatchsquad.boardgame

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TILT = 0.62f

@Composable
fun BoardScreen(civName: String, onBack: () -> Unit) {
    var seed by remember { mutableStateOf(System.currentTimeMillis()) }
    val board = remember(seed) { buildBoard(seed) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1B1F2A))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("You: $civName", color = Color(0xFFE8C547), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Goal: first to 100 pop", color = Color(0xFFF4F1E8), fontSize = 13.sp)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
        ) {
            drawBoard(board)
        }

        Legend()

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
            Button(onClick = { seed = System.nanoTime() }) { Text("New board") }
            Button(onClick = onBack) { Text("Back") }
        }
    }
}

@Composable
private fun Legend() {
    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (t in Terrain.values()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(t.top)
                )
                Text(
                    "  ${t.label} gives ${t.resource.label}",
                    color = Color(0xFFF4F1E8),
                    fontSize = 12.sp
                )
            }
        }
    }
}

private fun DrawScope.drawBoard(board: List<Hex>) {
    val s = size.width * 0.92f / (sqrt(3f) * 5f)
    val depth = s * 0.28f
    val ox = size.width / 2f
    val oy = size.height / 2f - depth / 2f

    val ordered = board.sortedWith(compareBy({ it.r }, { it.q }))
    for (h in ordered) {
        val cx = ox + s * sqrt(3f) * (h.q + h.r / 2f)
        val cy = oy + s * 1.5f * h.r * TILT
        drawHex(cx, cy, s, depth, h)
    }
}

private fun corner(cx: Float, cy: Float, s: Float, i: Int): Offset {
    val a = (PI / 180.0 * (30.0 + 60.0 * i)).toFloat()
    return Offset(cx + s * cos(a), cy + s * sin(a) * TILT)
}

private fun DrawScope.drawHex(cx: Float, cy: Float, s: Float, depth: Float, h: Hex) {
    val pts = List(6) { corner(cx, cy, s, it) }

    // Side walls: the three corners facing the viewer (i = 0..3 covers 30, 90, 150, 210 degrees).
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

    // Number token
    val r = s * 0.34f
    val tokenCenter = Offset(cx, cy)
    drawCircle(Color(0xFFF1E6C8), radius = r, center = tokenCenter)
    drawCircle(Color(0x66000000), radius = r, center = tokenCenter, style = Stroke(width = 2f))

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
        tokenCenter.x,
        tokenCenter.y + paint.textSize * 0.35f,
        paint
    )
}
