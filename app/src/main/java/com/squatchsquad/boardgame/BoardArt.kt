package com.squatchsquad.boardgame

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val TILT = 0.62f

private fun DrawScope.tri(a: Offset, b: Offset, c: Offset, color: Color) {
    val p = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        close()
    }
    drawPath(p, color)
}

// Decoration spots around the token, rotated per hex so the board doesn't look stamped.
private fun slots(cx: Float, cy: Float, s: Float, idx: Int, count: Int): List<Offset> {
    val step = 360 / count
    val out = ArrayList<Offset>()
    for (k in 0 until count) {
        val a = (PI / 180.0 * ((k * step + idx * 41) % 360)).toFloat()
        out.add(Offset(cx + cos(a) * s * 0.62f, cy + sin(a) * s * 0.62f * TILT))
    }
    // Back to front so closer shapes overlap farther ones.
    return out.sortedBy { it.y }
}

fun DrawScope.drawTerrainArt(terrain: Terrain, cx: Float, cy: Float, s: Float, idx: Int) {
    when (terrain) {
        Terrain.FOREST -> {
            val u = s * 0.22f
            for (b in slots(cx, cy, s, idx, 5)) {
                drawRect(
                    Color(0xFF5A3B1E),
                    topLeft = Offset(b.x - u * 0.12f, b.y - u * 0.3f),
                    size = Size(u * 0.24f, u * 0.3f)
                )
                tri(
                    Offset(b.x - u * 0.7f, b.y - u * 0.2f),
                    Offset(b.x + u * 0.7f, b.y - u * 0.2f),
                    Offset(b.x, b.y - u * 1.4f),
                    Color(0xFF245A22)
                )
                tri(
                    Offset(b.x - u * 0.55f, b.y - u * 0.75f),
                    Offset(b.x + u * 0.55f, b.y - u * 0.75f),
                    Offset(b.x, b.y - u * 1.8f),
                    Color(0xFF2F7A2C)
                )
            }
        }
        Terrain.HILLS -> {
            val u = s * 0.30f
            for (b in slots(cx, cy, s, idx, 3)) {
                tri(Offset(b.x - u, b.y), Offset(b.x + u, b.y), Offset(b.x, b.y - u * 1.4f), Color(0xFF6E727A))
                tri(Offset(b.x, b.y - u * 1.4f), Offset(b.x + u, b.y), Offset(b.x, b.y), Color(0xFF555960))
                tri(
                    Offset(b.x - u * 0.28f, b.y - u * 1.0f),
                    Offset(b.x + u * 0.28f, b.y - u * 1.0f),
                    Offset(b.x, b.y - u * 1.4f),
                    Color(0xFFEFF2F5)
                )
            }
        }
        Terrain.LAKE -> {
            val u = s * 0.22f
            val spots = slots(cx, cy, s, idx, 5)
            for (k in 0..2) {
                val b = spots[k]
                val wave = Path().apply {
                    moveTo(b.x - u, b.y)
                    quadraticBezierTo(b.x - u * 0.5f, b.y - u * 0.5f, b.x, b.y)
                    quadraticBezierTo(b.x + u * 0.5f, b.y + u * 0.5f, b.x + u, b.y)
                }
                drawPath(wave, Color(0xFFBFE1F7), style = Stroke(width = 3f))
            }
            for (k in 3..4) {
                val b = spots[k]
                val fish = Color(0xFFF2994A)
                drawOval(fish, topLeft = Offset(b.x - u * 0.6f, b.y - u * 0.3f), size = Size(u * 1.2f, u * 0.6f))
                tri(
                    Offset(b.x + u * 0.55f, b.y),
                    Offset(b.x + u * 1.05f, b.y - u * 0.35f),
                    Offset(b.x + u * 1.05f, b.y + u * 0.35f),
                    fish
                )
                drawCircle(Color(0xFF222222), radius = u * 0.08f, center = Offset(b.x - u * 0.35f, b.y - u * 0.05f))
            }
        }
        Terrain.GRASS -> {
            val u = s * 0.20f
            val spots = slots(cx, cy, s, idx, 5)
            for (k in 0..2) {
                val b = spots[k]
                val blade = Color(0xFF7A6A2A)
                drawLine(blade, b, Offset(b.x - u * 0.45f, b.y - u * 0.9f), strokeWidth = 3f)
                drawLine(blade, b, Offset(b.x, b.y - u * 1.1f), strokeWidth = 3f)
                drawLine(blade, b, Offset(b.x + u * 0.45f, b.y - u * 0.9f), strokeWidth = 3f)
            }
            for (k in 3..4) {
                val b = spots[k]
                val hide = Color(0xFF8B5A2B)
                drawLine(hide, Offset(b.x - u * 0.4f, b.y), Offset(b.x - u * 0.4f, b.y + u * 0.6f), strokeWidth = 3f)
                drawLine(hide, Offset(b.x + u * 0.4f, b.y), Offset(b.x + u * 0.4f, b.y + u * 0.6f), strokeWidth = 3f)
                drawOval(hide, topLeft = Offset(b.x - u * 0.7f, b.y - u * 0.5f), size = Size(u * 1.4f, u * 0.6f))
                drawCircle(hide, radius = u * 0.25f, center = Offset(b.x + u * 0.8f, b.y - u * 0.7f))
                drawLine(Color(0xFF4A2F14), Offset(b.x + u * 0.8f, b.y - u * 0.9f), Offset(b.x + u * 0.65f, b.y - u * 1.3f), strokeWidth = 2f)
                drawLine(Color(0xFF4A2F14), Offset(b.x + u * 0.8f, b.y - u * 0.9f), Offset(b.x + u * 0.95f, b.y - u * 1.3f), strokeWidth = 2f)
            }
        }
        Terrain.FLINT -> {
            val u = s * 0.26f
            for (b in slots(cx, cy, s, idx, 4)) {
                tri(Offset(b.x - u * 0.4f, b.y), Offset(b.x + u * 0.4f, b.y), Offset(b.x - u * 0.05f, b.y - u * 1.3f), Color(0xFF2E2540))
                tri(Offset(b.x - u * 0.05f, b.y - u * 1.3f), Offset(b.x + u * 0.4f, b.y), Offset(b.x + u * 0.05f, b.y), Color(0xFF7E6A9C))
            }
        }
    }
}

fun DrawScope.drawBuilding(p: Offset, level: Int, color: Color, s: Float) {
    val w = s * 0.30f
    val h = s * 0.20f
    val outline = Color(0xFF222222)
    if (level == 2) {
        // Tower beside the main house marks a city.
        drawRect(color, topLeft = Offset(p.x - w * 0.95f, p.y - h * 1.9f), size = Size(w * 0.5f, h * 1.9f))
        drawRect(outline, topLeft = Offset(p.x - w * 0.95f, p.y - h * 1.9f), size = Size(w * 0.5f, h * 1.9f), style = Stroke(2f))
        tri(
            Offset(p.x - w * 1.05f, p.y - h * 1.9f),
            Offset(p.x - w * 0.35f, p.y - h * 1.9f),
            Offset(p.x - w * 0.7f, p.y - h * 1.9f - s * 0.14f),
            Color(0xFF3B2A1A)
        )
    }
    drawRect(color, topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h))
    drawRect(outline, topLeft = Offset(p.x - w / 2f, p.y - h), size = Size(w, h), style = Stroke(2f))
    tri(
        Offset(p.x - w * 0.62f, p.y - h),
        Offset(p.x + w * 0.62f, p.y - h),
        Offset(p.x, p.y - h - s * 0.17f),
        Color(0xFF3B2A1A)
    )
}
