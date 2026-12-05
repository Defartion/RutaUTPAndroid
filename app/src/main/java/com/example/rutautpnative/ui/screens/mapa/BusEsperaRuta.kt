package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.rutautpnative.ui.components.reducirMovimiento
import com.example.rutautpnative.ui.theme.OnSurfaceVariant
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

//----Espera de la ruta (BusEsperaRuta de iOS a27ac4e)----
// Si la búsqueda tarda más de 1 s, la ventana «Buscando paradero y
// transporte…» se alarga y muestra un micro pixelado que avanza por su camino
// hasta que llega la ruta. Las búsquedas rápidas no llegan a verlo, y TalkBack
// sigue leyendo solo el aviso.

/** Por debajo de esta espera la búsqueda se considera rápida. */
private const val ESPERA_MS = 1_000L

@Composable
internal fun BusEsperaRuta(modifier: Modifier = Modifier) {
    val reducir = reducirMovimiento()
    var visible by remember { mutableStateOf(false) }
    // La espera empieza con la ventana: se compone junto al aviso.
    LaunchedEffect(Unit) {
        delay(ESPERA_MS)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.clearAndSetSemantics { },
        enter = if (reducir) EnterTransition.None else fadeIn(tween(400)) + expandVertically(tween(400)),
        exit = ExitTransition.None
    ) {
        BusPixelado(Modifier.padding(top = 4.dp))
    }
}

/// Micro de píxeles en la tinta gris del aviso: carrocería con ventanas y
/// puerta. Se queda en su sitio y parece avanzar: las ruedas giran, se mece y
/// levanta polvo, mientras el camino, el paradero y las nubes pasan hacia
/// atrás más tenues. Es un dibujo propio hecho con rectángulos.
///
/// Indica que la búsqueda sigue, como el indicador de actividad: no es
/// decoración y se mueve también con Ahorro de batería. Dura lo que la
/// búsqueda. Queda quieto con «Quitar animaciones» y en segundo plano.
@Composable
private fun BusPixelado(modifier: Modifier = Modifier) {
    val reducir = reducirMovimiento()
    val ciclo = LocalLifecycleOwner.current.lifecycle
    var enPrimerPlano by remember { mutableStateOf(ciclo.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(ciclo) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) enPrimerPlano = true
            if (evento == Lifecycle.Event.ON_PAUSE) enPrimerPlano = false
        }
        ciclo.addObserver(observador)
        onDispose { ciclo.removeObserver(observador) }
    }
    val animar = !reducir && enPrimerPlano
    val inicio = remember { System.nanoTime() }
    var segundos by remember { mutableDoubleStateOf(0.0) }
    // Hasta 30 cuadros por segundo; el reloj sigue desde el inicio, como el
    // TimelineView de iOS, y solo se lee al dibujar (no recompone).
    LaunchedEffect(animar) {
        if (!animar) return@LaunchedEffect
        var ultimo = 0L
        while (true) {
            withFrameNanos { ahora ->
                if (ahora - ultimo >= 33_000_000L) {
                    ultimo = ahora
                    segundos = maxOf(0.0, (System.nanoTime() - inicio) / 1e9)
                }
            }
        }
    }
    val gris = OnSurfaceVariant
    Box(
        modifier
            .fillMaxWidth()
            .height((FILAS * PIXEL_DP).dp)
            // El camino y el paradero entran y salen por los bordes sin un corte seco.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent, 0.06f to Color.Black,
                        0.94f to Color.Black, 1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        Canvas(Modifier.matchParentSize()) {
            dibujarEscena(gris, if (animar) segundos else null)
        }
    }
}

private class Celda(val x: Int, val y: Int)

/** Lado de cada píxel del dibujo, en dp: nítido en pantallas 2x y 3x. */
private const val PIXEL_DP = 2
/** Píxeles del dibujo que el camino pasa hacia atrás cada segundo. */
private const val VELOCIDAD = 40.0
/** Fila de la línea del camino; debajo quedan las piedritas. */
private const val FILA_CAMINO = 19
private const val FILAS = 23
private const val ANCHO_MICRO = 30
private const val ANCHO_NUBE = 12
private const val ANCHO_PARADERO = 5

private fun celdas(dibujo: List<String>): List<Celda> = buildList {
    dibujo.forEachIndexed { fila, linea ->
        linea.forEachIndexed { columna, caracter -> if (caracter == 'X') add(Celda(columna, fila)) }
    }
}

/** De perfil y mirando a la derecha. Las ruedas entran en los huecos de las dos últimas filas. */
private val CARROCERIA = celdas(listOf(
    "..XXXXXXXXXXXXXXXXXXXXXXXXXX..",
    ".XXXXXXXXXXXXXXXXXXXXXXXXXXXX.",
    ".X....X....X....X....X..X...XX",
    ".X....X....X....X....X..X....X",
    ".X....X....X....X....X..X....X",
    ".XXXXXXXXXXXXXXXXXXXXX..XXXXXX",
    ".XXXXXXXXXXXXXXXXXXXXX..XXXXXX",
    ".XXXXXXXXXXXXXXXXXXXXX..XXXX.X",
    ".XXXXXXXXXXXXXXXXXXXXXXXXXXXXX",
    ".XXX....XXXXXXXXXXXX....XXXXXX",
    "..XX....XXXXXXXXXXXX....XXXXX.",
))

/** Dos posiciones del rayo: al alternarlas, la rueda gira. */
private val RUEDAS = listOf(
    celdas(listOf(".XX.", "XX.X", "X.XX", ".XX.")),
    celdas(listOf(".XX.", "X.XX", "XX.X", ".XX.")),
)

private val NUBE = celdas(listOf(
    "....XXXX....",
    "..XX....XX..",
    ".X........XX",
    "XXXXXXXXXXXX",
))

/** Letrero sobre su poste, apoyado en el camino. */
private val PARADERO = celdas(List(4) { "XXXXX" } + List(8) { "..X.." })

/** Piedritas del camino en un patrón fijo y disperso: (fila bajo el camino, largo). */
private fun piedra(columna: Int): Pair<Int, Int>? {
    var h = (columna + 1).toUInt() * 2_654_435_761u
    h = h xor (h shr 15)
    return when (h % 13u) {
        0u -> 2 to 2
        7u -> 3 to 1
        else -> null
    }
}

private fun envolver(valor: Int, modulo: Int): Int = ((valor % modulo) + modulo) % modulo

/** `t` nulo dibuja la escena quieta: el micro parado y sin polvo. */
private fun DrawScope.dibujarEscena(gris: Color, t: Double?) {
    val p = PIXEL_DP.dp.toPx().roundToInt().coerceAtLeast(1).toFloat()
    val columnas = (size.width / p).toInt()
    if (columnas <= 0) return
    val tenue = gris.copy(alpha = gris.alpha * 0.4f)
    val celda = Size(p, p)

    fun pintar(dibujo: List<Celda>, x: Int, y: Int, color: Color) {
        for (c in dibujo) drawRect(color, Offset((x + c.x) * p, (y + c.y) * p), celda)
    }

    // Camino recorrido: las piedritas y el paradero pasan hacia atrás bajo
    // una línea continua.
    val recorrido = t?.let { (it * VELOCIDAD).toInt() } ?: 0
    for (columna in 0 until columnas) {
        val (fila, largo) = piedra(columna + recorrido) ?: continue
        drawRect(tenue, Offset(columna * p, (FILA_CAMINO + fila) * p), Size(largo * p, p))
    }

    // Nubes al fondo, mucho más lentas que el camino.
    val deriva = ((t ?: 0.0) * 3).toInt()
    for ((fila, base) in listOf(1 to 0.12, 0 to 0.6)) {
        val x = envolver((columnas * base).toInt() + ANCHO_NUBE - deriva, columnas + ANCHO_NUBE) - ANCHO_NUBE
        pintar(NUBE, x, fila, tenue)
    }

    // Un paradero cada tanto: sale por la izquierda y, tras un tramo de
    // camino vacío, vuelve a aparecer por la derecha.
    val xParadero = envolver(columnas * 4 / 5 + ANCHO_PARADERO - recorrido, columnas + 70) - ANCHO_PARADERO
    pintar(PARADERO, xParadero, FILA_CAMINO - 12, tenue)

    // El micro se queda al centro: ruedas que giran y un vaivén de un
    // píxel sobre ellas.
    val x = (columnas - ANCHO_MICRO) / 2
    val paso = t?.let { (it * 10).toInt() } ?: 0
    val rueda = RUEDAS[paso % 2]
    val salto = (paso / 2) % 2
    val filaRuedas = FILA_CAMINO - 4

    // Polvo de la rueda de atrás: sube un poco, se queda atrás con el camino
    // y se deshace. Cada grano sale a su turno y a su altura.
    if (t != null) {
        val vida = 0.6
        val alturas = listOf(3, 5, 2, 4, 3, 6)
        alturas.forEachIndexed { indice, altura ->
            val edad = (t + vida * indice / alturas.size) % vida
            val avance = edad / vida
            val lado = if (avance < 0.45) 2 else 1
            val polvoX = x + 3 - lado - indice % 3 - (edad * VELOCIDAD * 0.8).toInt()
            val subida = 1 - (1 - avance) * (1 - avance)
            val polvoY = FILA_CAMINO - lado - (altura * subida).toInt()
            drawRect(gris.copy(alpha = gris.alpha * (0.55f * (1 - avance)).toFloat()),
                Offset(polvoX * p, polvoY * p), Size(lado * p, lado * p))
        }
    }

    // La tinta va encima: línea del camino, carrocería y ruedas.
    drawRect(gris, Offset(0f, FILA_CAMINO * p), Size(size.width, p))
    pintar(CARROCERIA, x, filaRuedas - 9 - salto, gris)
    pintar(rueda, x + 4, filaRuedas, gris)
    pintar(rueda, x + 20, filaRuedas, gris)
}
