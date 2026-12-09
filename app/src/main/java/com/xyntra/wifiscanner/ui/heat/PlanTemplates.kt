package com.xyntra.wifiscanner.ui.heat

import com.xyntra.wifiscanner.data.PlanKind
import com.xyntra.wifiscanner.i18n.tr

/**
 * Diseños de casas listos para usar en el Plano. Las medidas están en metros, con el origen
 * en la esquina de arriba a la izquierda. El primero (el ejemplo básico) es gratis; los
 * demás vienen con Premium.
 */
data class PlanTemplate(
    val id: String,
    val name: String,
    val description: String,
    val widthM: Float,
    val heightM: Float,
    val segments: List<Seg>,
    val labels: List<Lbl>,
    /** Dónde se pone el router (si se conoce). */
    val routerX: Float,
    val routerY: Float,
    val free: Boolean = false,
) {
    data class Seg(val kind: PlanKind, val x1: Float, val y1: Float, val x2: Float, val y2: Float)
    data class Lbl(val x: Float, val y: Float, val text: String)
}

object PlanTemplates {

    private val W = PlanKind.WALL
    private val D = PlanKind.DOOR
    private val V = PlanKind.WINDOW
    private fun s(k: PlanKind, x1: Float, y1: Float, x2: Float, y2: Float) = PlanTemplate.Seg(k, x1, y1, x2, y2)
    private fun l(x: Float, y: Float, t: String) = PlanTemplate.Lbl(x, y, t)

    /** Departamento de 2 dormitorios (10 × 12 m): el ejemplo gratis de siempre. */
    fun basic() = PlanTemplate(
        id = "dpto2", free = true,
        name = tr("Departamento de 2 dormitorios"),
        description = tr("Sala y comedor, cocina y 2 dormitorios. 10 × 12 m."),
        widthM = 10f, heightM = 12f,
        segments = listOf(
            // Arriba
            s(W, 0f, 0f, 2f, 0f), s(V, 2f, 0f, 4f, 0f), s(W, 4f, 0f, 7.5f, 0f), s(V, 7.5f, 0f, 9f, 0f), s(W, 9f, 0f, 10f, 0f),
            // Derecha
            s(W, 10f, 0f, 10f, 12f),
            // Abajo
            s(W, 0f, 12f, 1.5f, 12f), s(V, 1.5f, 12f, 3.5f, 12f), s(W, 3.5f, 12f, 6.5f, 12f), s(V, 6.5f, 12f, 8.5f, 12f), s(W, 8.5f, 12f, 10f, 12f),
            // Izquierda con la puerta de entrada
            s(W, 0f, 0f, 0f, 2.5f), s(D, 0f, 2.5f, 0f, 3.5f), s(W, 0f, 3.5f, 0f, 12f),
            // Pared del medio con las puertas de los dormitorios
            s(W, 0f, 6f, 1.5f, 6f), s(D, 1.5f, 6f, 2.5f, 6f), s(W, 2.5f, 6f, 6.5f, 6f), s(D, 6.5f, 6f, 7.5f, 6f), s(W, 7.5f, 6f, 10f, 6f),
            // Entre los dormitorios y la cocina
            s(W, 5f, 6f, 5f, 12f), s(W, 6.5f, 0f, 6.5f, 2.5f),
        ),
        labels = listOf(
            l(3f, 3.4f, tr("Sala y comedor")), l(8.25f, 1.6f, tr("Cocina")),
            l(2.5f, 9f, tr("Dormitorio")), l(7.5f, 9f, tr("Dormitorio 2")),
        ),
        routerX = 5.6f, routerY = 5f,
    )

    /** Diseños Premium. */
    fun premium(): List<PlanTemplate> = listOf(
        PlanTemplate(
            id = "mono",
            name = tr("Monoambiente"),
            description = tr("Un solo ambiente con cocina y baño. 7 × 8 m."),
            widthM = 7f, heightM = 8f,
            segments = listOf(
                s(W, 0f, 0f, 2f, 0f), s(V, 2f, 0f, 4.5f, 0f), s(W, 4.5f, 0f, 7f, 0f),
                s(W, 7f, 0f, 7f, 8f),
                s(W, 0f, 8f, 4f, 8f), s(D, 4f, 8f, 5f, 8f), s(W, 5f, 8f, 7f, 8f),
                s(W, 0f, 0f, 0f, 3f), s(V, 0f, 3f, 0f, 5f), s(W, 0f, 5f, 0f, 8f),
                // Baño arriba a la derecha
                s(W, 5f, 0f, 5f, 1.5f), s(D, 5f, 1.5f, 5f, 2.5f), s(W, 5f, 2.5f, 7f, 2.5f),
            ),
            labels = listOf(l(2.8f, 3.5f, tr("Sala y dormitorio")), l(1.5f, 7f, tr("Cocina")), l(6f, 1.3f, tr("Baño"))),
            routerX = 3f, routerY = 6f,
        ),
        PlanTemplate(
            id = "dpto1",
            name = tr("Departamento de 1 dormitorio"),
            description = tr("Sala, cocina, baño y 1 dormitorio. 8 × 9 m."),
            widthM = 8f, heightM = 9f,
            segments = listOf(
                s(W, 0f, 0f, 1.5f, 0f), s(V, 1.5f, 0f, 3.5f, 0f), s(W, 3.5f, 0f, 5f, 0f), s(V, 5f, 0f, 6.5f, 0f), s(W, 6.5f, 0f, 8f, 0f),
                s(W, 8f, 0f, 8f, 9f),
                s(W, 0f, 9f, 1f, 9f), s(D, 1f, 9f, 2f, 9f), s(W, 2f, 9f, 5f, 9f), s(V, 5f, 9f, 7f, 9f), s(W, 7f, 9f, 8f, 9f),
                s(W, 0f, 0f, 0f, 9f),
                // Dormitorio arriba a la derecha
                s(W, 4.5f, 0f, 4.5f, 3.3f), s(D, 4.5f, 3.3f, 4.5f, 4.3f), s(W, 4.5f, 4.3f, 4.5f, 4.5f), s(W, 4.5f, 4.5f, 8f, 4.5f),
                // Baño abajo a la derecha
                s(W, 5.5f, 6.5f, 8f, 6.5f), s(D, 5.5f, 6.5f, 5.5f, 7.4f), s(W, 5.5f, 7.4f, 5.5f, 9f),
            ),
            labels = listOf(
                l(6.25f, 2.2f, tr("Dormitorio")), l(2.3f, 3f, tr("Sala y comedor")),
                l(2.5f, 7.5f, tr("Cocina")), l(6.75f, 7.9f, tr("Baño")),
            ),
            routerX = 3.5f, routerY = 5f,
        ),
        PlanTemplate(
            id = "dpto3",
            name = tr("Departamento de 3 dormitorios"),
            description = tr("Sala y comedor, cocina, baño y 3 dormitorios. 12 × 12 m."),
            widthM = 12f, heightM = 12f,
            segments = listOf(
                s(W, 0f, 0f, 1f, 0f), s(V, 1f, 0f, 3f, 0f), s(W, 3f, 0f, 5f, 0f), s(V, 5f, 0f, 7f, 0f), s(W, 7f, 0f, 9f, 0f), s(V, 9f, 0f, 11f, 0f), s(W, 11f, 0f, 12f, 0f),
                s(W, 12f, 0f, 12f, 12f),
                s(W, 0f, 12f, 1.5f, 12f), s(V, 1.5f, 12f, 3.5f, 12f), s(W, 3.5f, 12f, 8f, 12f), s(V, 8f, 12f, 10f, 12f), s(W, 10f, 12f, 12f, 12f),
                s(W, 0f, 0f, 0f, 7f), s(D, 0f, 7f, 0f, 8f), s(W, 0f, 8f, 0f, 12f),
                // Tres dormitorios arriba
                s(W, 4f, 0f, 4f, 4.5f), s(W, 8f, 0f, 8f, 4.5f),
                s(W, 0f, 4.5f, 2.5f, 4.5f), s(D, 2.5f, 4.5f, 3.5f, 4.5f), s(W, 3.5f, 4.5f, 6.5f, 4.5f), s(D, 6.5f, 4.5f, 7.5f, 4.5f),
                s(W, 7.5f, 4.5f, 9f, 4.5f), s(D, 9f, 4.5f, 10f, 4.5f), s(W, 10f, 4.5f, 12f, 4.5f),
                // Baño
                s(W, 8f, 4.5f, 8f, 5.5f), s(D, 8f, 5.5f, 8f, 6.5f), s(W, 8f, 6.5f, 8f, 7f), s(W, 8f, 7f, 12f, 7f),
                // Cocina
                s(W, 8f, 9f, 8f, 12f), s(W, 8f, 9f, 9f, 9f), s(D, 9f, 9f, 10f, 9f), s(W, 10f, 9f, 12f, 9f),
            ),
            labels = listOf(
                l(2f, 2.2f, tr("Dormitorio")), l(6f, 2.2f, tr("Dormitorio 2")), l(10f, 2.2f, tr("Dormitorio 3")),
                l(10f, 5.8f, tr("Baño")), l(10f, 10.5f, tr("Cocina")), l(4f, 9f, tr("Sala y comedor")),
            ),
            routerX = 5f, routerY = 7.2f,
        ),
        PlanTemplate(
            id = "casa_patio",
            name = tr("Casa con patio"),
            description = tr("2 dormitorios, sala, cocina, baño y patio atrás. 10 × 14 m."),
            widthM = 10f, heightM = 14f,
            segments = listOf(
                s(W, 0f, 0f, 2f, 0f), s(V, 2f, 0f, 4f, 0f), s(W, 4f, 0f, 6f, 0f), s(V, 6f, 0f, 8f, 0f), s(W, 8f, 0f, 10f, 0f),
                s(W, 10f, 0f, 10f, 14f),
                s(W, 0f, 0f, 0f, 6f), s(D, 0f, 6f, 0f, 7f), s(W, 0f, 7f, 0f, 14f),
                // Fondo de la casa, con la puerta al patio
                s(W, 0f, 10f, 3f, 10f), s(D, 3f, 10f, 4.5f, 10f), s(W, 4.5f, 10f, 6f, 10f), s(V, 6f, 10f, 8f, 10f), s(W, 8f, 10f, 10f, 10f),
                s(W, 0f, 14f, 10f, 14f),
                // Dormitorios
                s(W, 5f, 0f, 5f, 4.5f),
                s(W, 0f, 4.5f, 1.5f, 4.5f), s(D, 1.5f, 4.5f, 2.5f, 4.5f), s(W, 2.5f, 4.5f, 6.5f, 4.5f), s(D, 6.5f, 4.5f, 7.5f, 4.5f), s(W, 7.5f, 4.5f, 10f, 4.5f),
                // Baño
                s(W, 7f, 4.5f, 7f, 5f), s(D, 7f, 5f, 7f, 6f), s(W, 7f, 6f, 7f, 7f), s(W, 7f, 7f, 10f, 7f),
            ),
            labels = listOf(
                l(2.5f, 2.2f, tr("Dormitorio")), l(7.5f, 2.2f, tr("Dormitorio 2")), l(8.5f, 5.8f, tr("Baño")),
                l(3f, 7f, tr("Sala")), l(7f, 8.7f, tr("Cocina")), l(5f, 12f, tr("Patio")),
            ),
            routerX = 4.5f, routerY = 7f,
        ),
        PlanTemplate(
            id = "oficina",
            name = tr("Oficina pequeña"),
            description = tr("Escritorios, sala de reuniones, recepción y baño. 12 × 9 m."),
            widthM = 12f, heightM = 9f,
            segments = listOf(
                s(W, 0f, 0f, 1f, 0f), s(V, 1f, 0f, 4f, 0f), s(W, 4f, 0f, 8f, 0f), s(V, 8f, 0f, 11f, 0f), s(W, 11f, 0f, 12f, 0f),
                s(W, 12f, 0f, 12f, 9f),
                s(W, 0f, 9f, 5f, 9f), s(D, 5f, 9f, 6.5f, 9f), s(W, 6.5f, 9f, 12f, 9f),
                s(W, 0f, 0f, 0f, 9f),
                // Sala de reuniones
                s(W, 8f, 0f, 8f, 2.8f), s(D, 8f, 2.8f, 8f, 3.8f), s(W, 8f, 3.8f, 8f, 4f), s(W, 8f, 4f, 12f, 4f),
                // Baño
                s(W, 9.5f, 6.5f, 12f, 6.5f), s(D, 9.5f, 6.5f, 9.5f, 7.5f), s(W, 9.5f, 7.5f, 9.5f, 9f),
            ),
            labels = listOf(
                l(10f, 2f, tr("Sala de reuniones")), l(4f, 3.5f, tr("Escritorios")),
                l(4f, 7.6f, tr("Recepción")), l(10.75f, 7.9f, tr("Baño")),
            ),
            routerX = 5f, routerY = 5f,
        ),
    )
}
