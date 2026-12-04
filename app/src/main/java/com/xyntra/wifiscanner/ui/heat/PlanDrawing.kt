package com.xyntra.wifiscanner.ui.heat

import androidx.compose.ui.geometry.Offset
import kotlin.math.atan2
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xyntra.wifiscanner.data.PlanItem
import com.xyntra.wifiscanner.data.PlanKind
import kotlin.math.hypot
import kotlin.math.max

/**
 * Dibujo del plano de la casa (paredes, puertas, ventanas y nombres de ambientes).
 * Lo usan el editor del plano y el mapa de calor, para que se vean igual en los dos.
 */
object PlanDrawing {

    /** Grosor de una pared, en metros (se dibuja a escala, con un mínimo para que se vea). */
    private const val WALL_M = 0.14f

    data class Colors(
        val wall: Color,
        val door: Color,
        val window: Color,
        val background: Color,
        val label: Color,
    )

    fun DrawScope.drawPlan(
        items: List<PlanItem>,
        view: HeatGeometry.View,
        widthM: Float,
        heightM: Float,
        colors: Colors,
        measurer: TextMeasurer,
        wallAlpha: Float = 1f,
    ) {
        val wallPx = max(3f, WALL_M * view.scale)
        fun p(x: Float, y: Float) = Offset(view.sx(x * widthM), view.sy(y * heightM))

        // Primero las paredes; luego puertas y ventanas "cortan" la pared por encima
        items.filter { it.kind == PlanKind.WALL }.forEach {
            drawLine(colors.wall.copy(alpha = wallAlpha), p(it.x1, it.y1), p(it.x2, it.y2), wallPx, StrokeCap.Square)
        }
        items.filter { it.kind == PlanKind.DOOR }.forEach {
            drawDoor(p(it.x1, it.y1), p(it.x2, it.y2), wallPx, colors)
        }
        items.filter { it.kind == PlanKind.WINDOW }.forEach {
            drawWindow(p(it.x1, it.y1), p(it.x2, it.y2), wallPx, colors)
        }
        items.filter { it.kind == PlanKind.LABEL && !it.label.isNullOrBlank() }.forEach {
            val c = p(it.x1, it.y1)
            val t = measurer.measure(
                it.label!!,
                TextStyle(color = colors.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            )
            drawText(t, topLeft = Offset(c.x - t.size.width / 2f, c.y - t.size.height / 2f))
        }
    }

    /**
     * Puerta como en los planos de arquitecto: el hueco en la pared, la hoja abierta
     * y el arco que marca por dónde se abre. Así no se confunde con una pared.
     */
    fun DrawScope.drawDoor(a: Offset, b: Offset, wallPx: Float, colors: Colors) {
        drawLine(colors.background, a, b, wallPx + 2f, StrokeCap.Butt)
        val len = hypot(b.x - a.x, b.y - a.y)
        if (len < 1f) return
        val nx = -(b.y - a.y) / len
        val ny = (b.x - a.x) / len
        val leafEnd = Offset(a.x + nx * len, a.y + ny * len)
        val start = Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat()
        val box = Size(len * 2f, len * 2f)
        val topLeft = Offset(a.x - len, a.y - len)
        // Zona de apertura, apenas sombreada
        drawArc(colors.door.copy(alpha = 0.14f), start, 90f, useCenter = true, topLeft = topLeft, size = box)
        // Arco de apertura y hoja de la puerta
        drawArc(colors.door.copy(alpha = 0.8f), start, 90f, useCenter = false, topLeft = topLeft, size = box, style = Stroke(1.5f))
        drawLine(colors.door, a, leafEnd, max(2.5f, wallPx * 0.35f), StrokeCap.Round)
        // Marcos en los dos lados del hueco
        val fx = nx * wallPx * 0.7f
        val fy = ny * wallPx * 0.7f
        drawLine(colors.door, Offset(a.x - fx, a.y - fy), Offset(a.x + fx, a.y + fy), 3f)
        drawLine(colors.door, Offset(b.x - fx, b.y - fy), Offset(b.x + fx, b.y + fy), 3f)
    }

    /** Ventana: un marco relleno de celeste, del grosor de la pared, con una línea al medio (el vidrio). */
    fun DrawScope.drawWindow(a: Offset, b: Offset, wallPx: Float, colors: Colors) {
        drawLine(colors.background, a, b, wallPx + 2f, StrokeCap.Butt)
        val len = hypot(b.x - a.x, b.y - a.y)
        if (len < 1f) return
        val half = max(3f, wallPx * 0.55f)
        val nx = -(b.y - a.y) / len * half
        val ny = (b.x - a.x) / len * half
        val frame = Path().apply {
            moveTo(a.x + nx, a.y + ny); lineTo(b.x + nx, b.y + ny)
            lineTo(b.x - nx, b.y - ny); lineTo(a.x - nx, a.y - ny); close()
        }
        drawPath(frame, colors.window.copy(alpha = 0.35f))
        drawPath(frame, colors.window, style = Stroke(2f))
        drawLine(colors.window, a, b, 1.5f)
    }

    /** Muestra pequeña para la leyenda (pared, puerta o ventana) en un lienzo de unos 34×22 dp. */
    fun DrawScope.drawLegendSymbol(kind: PlanKind, colors: Colors) {
        val y = size.height * 0.72f
        val a = Offset(size.width * 0.12f, y)
        val b = Offset(size.width * 0.88f, y)
        val wallPx = size.height * 0.2f
        when (kind) {
            PlanKind.WALL -> drawLine(colors.wall, a, b, wallPx, StrokeCap.Square)
            PlanKind.DOOR -> {
                drawLine(colors.wall, Offset(0f, y), a, wallPx, StrokeCap.Butt)
                drawLine(colors.wall, b, Offset(size.width, y), wallPx, StrokeCap.Butt)
                // Puerta pequeña: la hoja hacia arriba
                val d = Offset(size.width * 0.3f, y)
                val e = Offset(size.width * 0.7f, y)
                drawLine(colors.wall, a, d, wallPx, StrokeCap.Butt)
                drawLine(colors.wall, e, b, wallPx, StrokeCap.Butt)
                drawDoor(e, d, wallPx, colors)
            }
            PlanKind.WINDOW -> {
                drawLine(colors.wall, Offset(0f, y), a, wallPx, StrokeCap.Butt)
                drawLine(colors.wall, b, Offset(size.width, y), wallPx, StrokeCap.Butt)
                drawWindow(a, b, wallPx, colors)
            }
            else -> Unit
        }
    }
}
