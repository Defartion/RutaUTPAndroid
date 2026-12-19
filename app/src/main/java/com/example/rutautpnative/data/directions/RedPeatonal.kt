package com.example.rutautpnative.data.directions

import com.example.rutautpnative.data.geo.PolylineMatching
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.PriorityQueue
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Red pública de Trujillo generada por tools/generar_red_peatonal.py.
 * Los cruces se conectan por nodo de OSM, nunca por superposición en pantalla. */
internal class RedPeatonal(input: InputStream) {
    private val lat: IntArray
    private val lon: IntArray
    private val offsets: IntArray
    private val vecinos: IntArray
    private val salto: Int

    init {
        val datos = ByteBuffer.wrap(input.readBytes()).asIntBuffer()
        require(datos.get() == 0x52545031) // RTP1, enteros big endian
        val n = datos.get()
        val arcos = datos.get()
        salto = datos.get()
        require(n > 0 && arcos > 0 && datos.remaining() == 3 * n + 1 + arcos)
        lat = IntArray(n).also { datos.get(it) }
        lon = IntArray(n).also { datos.get(it) }
        offsets = IntArray(n + 1).also { datos.get(it) }
        vecinos = IntArray(arcos).also { datos.get(it) }
    }

    private data class Ajuste(val a: Int, val b: Int, val x: Double, val y: Double) {
        fun punto() = LatLng(y / E7, x / E7)
    }

    // Proyección local en metros. La misma métrica en los arcos y la heurística
    // mantiene admisible A*. Las distancias mostradas se calculan sobre la esfera.
    private fun distancia(i: Int, x: Double, y: Double): Double {
        val dx = (lon[i] - x) * MX
        val dy = (lat[i] - y) * MY
        return sqrt(dx * dx + dy * dy)
    }

    /** Ajuste al segmento, incluso a media cuadra. Los nodos están ordenados
     * por latitud y cada arco mide a lo sumo «salto» en ese eje. */
    private fun ajustar(p: LatLng): Ajuste? {
        val x = p.longitude * E7
        val y = p.latitude * E7
        val radio = AJUSTE_MAXIMO / MY
        var i = lat.binarySearch((y - radio - salto).toInt() - 1)
        if (i < 0) i = -i - 1
        var mejor: Ajuste? = null
        var minimo = AJUSTE_MAXIMO * AJUSTE_MAXIMO
        while (i < lat.size && lat[i] <= y + radio) {
            for (k in offsets[i] until offsets[i + 1]) {
                val j = vecinos[k]
                if (j <= i) continue
                val dx = (lon[j] - lon[i]) * MX
                val dy = (lat[j] - lat[i]) * MY
                val longitud2 = dx * dx + dy * dy
                if (longitud2 == 0.0) continue
                val px = (x - lon[i]) * MX
                val py = (y - lat[i]) * MY
                val t = ((px * dx + py * dy) / longitud2).coerceIn(0.0, 1.0)
                val ex = px - t * dx
                val ey = py - t * dy
                val d2 = ex * ex + ey * ey
                if (d2 < minimo) {
                    minimo = d2
                    mejor = Ajuste(i, j, x - ex / MX, y - ey / MY)
                }
            }
            i++
        }
        return mejor
    }

    private data class Paso(val nodo: Int, val costo: Double, val estimacion: Double)

    suspend fun ruta(origen: LatLng, destino: LatLng): DirectionsService.Resultado.Exito? {
        val inicio = ajustar(origen) ?: return null
        val fin = ajustar(destino) ?: return null
        val puntos = if (inicio.a == fin.a && inicio.b == fin.b) listOf(inicio.punto(), fin.punto())
            else camino(inicio, fin) ?: return null
        val metros = PolylineMatching.totalLengthMeters(listOf(origen) + puntos + destino)
        return DirectionsService.Resultado.Exito(puntos, metros.roundToInt(), usaRedLocal = true)
    }

    private suspend fun camino(inicio: Ajuste, fin: Ajuste): List<LatLng>? {
        val contexto = currentCoroutineContext()
        val cola = PriorityQueue<Paso>(compareBy { it.estimacion })
        val costos = DoubleArray(lat.size) { Double.POSITIVE_INFINITY }
        val anterior = IntArray(lat.size)
        fun ofrecer(i: Int, costo: Double, desde: Int) {
            if (costo >= costos[i]) return
            costos[i] = costo
            anterior[i] = desde
            cola.add(Paso(i, costo, costo + distancia(i, fin.x, fin.y)))
        }
        ofrecer(inicio.a, distancia(inicio.a, inicio.x, inicio.y), -1)
        ofrecer(inicio.b, distancia(inicio.b, inicio.x, inicio.y), -1)
        var pasos = 0
        while (cola.isNotEmpty()) {
            if (pasos++ % 256 == 0) contexto.ensureActive()
            val paso = cola.remove()
            val i = paso.nodo
            if (paso.costo > costos[i]) continue
            if (i == fin.a || i == fin.b) {
                val puntos = arrayListOf(fin.punto())
                var j = i
                while (j != -1) {
                    puntos.add(LatLng(lat[j] / E7, lon[j] / E7))
                    j = anterior[j]
                }
                puntos.add(inicio.punto())
                puntos.reverse()
                return puntos
            }
            for (k in offsets[i] until offsets[i + 1]) {
                val j = vecinos[k]
                ofrecer(j, paso.costo + distancia(j, lon[i].toDouble(), lat[i].toDouble()), i)
            }
        }
        return null
    }

    private companion object {
        const val E7 = 10_000_000.0
        const val MX = 110_100.0 / E7
        const val MY = 111_195.0 / E7
        const val AJUSTE_MAXIMO = 85.0
    }
}
