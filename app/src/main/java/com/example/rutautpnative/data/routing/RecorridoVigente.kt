package com.example.rutautpnative.data.routing

import com.example.rutautpnative.data.geo.PolylineMatching
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.tracking.RouteChangesService.AlertaCambio
import com.google.android.gms.maps.model.LatLng
import kotlin.math.cos
import kotlin.math.hypot

/** Aplica los tramos confirmados a la geometría del feed y retira sus paraderos interiores. */
object RecorridoVigente {
    private const val RADIO_EXTREMO = 60.0
    private const val LARGO_MAXIMO = 5_000.0
    private const val MARGEN_CRUCE = 20.0

    data class Cierre(val aviso: AlertaCambio, val inicio: Double, val fin: Double)

    fun tramoCerrado(aviso: AlertaCambio, shape: List<LatLng>, acumuladas: DoubleArray): Cierre? {
        val fin = aviso.coordenadaFin ?: return null
        val inicios = pasadas(aviso.coordenada, shape, acumuladas)
        val fines = pasadas(fin, shape, acumuladas)
        return inicios.flatMap { inicio ->
            fines.filter { it > inicio && it - inicio <= LARGO_MAXIMO }.map { Cierre(aviso, inicio, it) }
        }.minWithOrNull(compareBy({ it.fin - it.inicio }, { it.inicio }, { it.fin }))
    }

    fun aplicar(avisos: List<AlertaCambio>, ruta: RutaGTFS): RutaGTFS {
        if (ruta.shape.size < 2) return ruta
        val relevantes = avisos.filter { it.routeId == ruta.id && it.motivo?.cambiaRecorrido == true && it.coordenadaFin != null }
        if (relevantes.isEmpty()) return ruta
        val shape = ruta.shape
        val acumuladas = PolylineMatching.distanciasAcumuladas(shape)
        val cierres = mutableListOf<Cierre>()
        relevantes.mapNotNull { tramoCerrado(it, shape, acumuladas) }
            .sortedWith(compareBy({ it.inicio }, { it.aviso.id })).forEach { cierre ->
                if (cierre.inicio >= (cierres.lastOrNull()?.fin ?: 0.0)) cierres.add(cierre)
            }
        if (cierres.isEmpty()) return ruta
        val desvios = cierres.filter { it.aviso.calleNueva.size >= 2 }
        val vigente = if (desvios.isEmpty()) shape else buildList {
            var cursor = 0.0
            for (cierre in desvios) {
                addAll(shape.indices.filter { acumuladas[it] >= cursor && acumuladas[it] < cierre.inicio }.map { shape[it] })
                add(punto(shape, acumuladas, cierre.inicio))
                addAll(cierre.aviso.calleNueva)
                add(punto(shape, acumuladas, cierre.fin))
                cursor = cierre.fin
            }
            addAll(shape.indices.filter { acumuladas[it] > cursor }.map { shape[it] })
        }
        var inferior = 0
        val paraderos = ruta.paraderos.filter { paradero ->
            val p = paradero.coordinate
            val cercano = (inferior until shape.size).minByOrNull { i ->
                val dx = (shape[i].longitude - p.longitude) * cos(Math.toRadians(p.latitude))
                val dy = shape[i].latitude - p.latitude
                dx * dx + dy * dy
            } ?: inferior
            inferior = cercano
            val segmento = (maxOf(0, cercano - 1)..minOf(cercano, shape.lastIndex - 1)).minByOrNull {
                proyeccion(p, shape[it], shape[it + 1]).second
            } ?: return@filter true
            val t = proyeccion(p, shape[segmento], shape[segmento + 1]).first
            val avance = acumuladas[segmento] + t * (acumuladas[segmento + 1] - acumuladas[segmento])
            cierres.none { avance > it.inicio + MARGEN_CRUCE && avance < it.fin - MARGEN_CRUCE }
        }
        return ruta.copy(shape = vigente, paraderos = paraderos, recorridoConCambios = true)
    }

    fun catalogo(avisos: List<AlertaCambio>, rutas: List<RutaGTFS>): List<RutaGTFS> {
        if (avisos.none { it.motivo?.cambiaRecorrido == true && it.coordenadaFin != null }) return rutas
        return rutas.map { aplicar(avisos, it) }
    }

    fun tramo(aviso: AlertaCambio, ruta: RutaGTFS): List<LatLng> {
        val shape = ruta.shape
        if (shape.size < 2) return emptyList()
        val acumuladas = PolylineMatching.distanciasAcumuladas(shape)
        val cierre = tramoCerrado(aviso, shape, acumuladas) ?: return emptyList()
        return listOf(punto(shape, acumuladas, cierre.inicio)) +
            shape.indices.filter { acumuladas[it] > cierre.inicio && acumuladas[it] < cierre.fin }.map { shape[it] } +
            punto(shape, acumuladas, cierre.fin)
    }

    private fun punto(shape: List<LatLng>, acumuladas: DoubleArray, metros: Double): LatLng =
        PolylineMatching.puntoEnFraccion(shape, acumuladas,
            if (acumuladas.last() > 0) metros / acumuladas.last() else 0.0, acumuladas.last())

    private fun pasadas(p: LatLng, shape: List<LatLng>, acumuladas: DoubleArray): List<Double> =
        (0 until shape.lastIndex).mapNotNull { i ->
            val (t, distancia) = proyeccion(p, shape[i], shape[i + 1])
            if (distancia <= RADIO_EXTREMO) acumuladas[i] + t * (acumuladas[i + 1] - acumuladas[i]) else null
        }

    private fun proyeccion(p: LatLng, a: LatLng, b: LatLng): Pair<Double, Double> {
        val kx = 111_320 * cos(Math.toRadians(p.latitude))
        val ax = (a.longitude - p.longitude) * kx
        val ay = (a.latitude - p.latitude) * 110_574
        val dx = (b.longitude - a.longitude) * kx
        val dy = (b.latitude - a.latitude) * 110_574
        val largo2 = dx * dx + dy * dy
        val t = if (largo2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / largo2).coerceIn(0.0, 1.0)
        return t to hypot(ax + t * dx, ay + t * dy)
    }
}
