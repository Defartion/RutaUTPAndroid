package com.example.rutautpnative.data.places

import android.content.Context
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta.Companion.normalizar
import com.example.rutautpnative.data.places.PlacesService.Sugerencia
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Lugares públicos y nombres alternativos del extracto de OpenStreetMap.
 * El índice viene normalizado para no procesar miles de nombres por tecla. */
internal class LugaresTrujillo(filas: Sequence<String>) {
    private data class Lugar(val destino: Sugerencia, val destacado: Boolean, val nombres: String, val actividad: String?)
    private val lugares = filas.map { linea ->
        val c = linea.split('\t')
        Lugar(Sugerencia(c[0], c[1], c[2].toDouble(), c[3].toDouble()), c[4] == "1", c[5], c.getOrNull(6))
    }.toList()

    // Solo negocios de alimentación identificados en el extracto, sin inferir
    // que un lugar es un restaurante únicamente porque su nombre se parece.
    val comercios by lazy {
        lugares.mapNotNull { lugar -> lugar.actividad?.let { lugar.destino to it } }
    }

    suspend fun buscar(texto: String, referencia: LatLng): List<Sugerencia> = withContext(Dispatchers.Default) {
        val consulta = normalizar(texto)
        if (consulta.length < 2) return@withContext emptyList()
        val palabras = consulta.split(' ').distinct()
        data class Resultado(val lugar: Lugar, val orden: Int, val distancia: Double)
        val resultados = ArrayList<Resultado>()
        lugares.forEachIndexed { i, lugar ->
            if (i % 256 == 0) ensureActive()
            if (!palabras.all { it in lugar.nombres }) return@forEachIndexed
            val orden = when {
                lugar.nombres == consulta -> 0
                lugar.nombres.startsWith(consulta) -> 1
                " $consulta" in lugar.nombres -> 2
                else -> 3
            }
            val punto = LatLng(lugar.destino.lat, lugar.destino.lon)
            resultados.add(Resultado(lugar, orden, GTFSRepository.distanciaMetros(referencia, punto)))
        }
        resultados.sortWith(compareBy({ it.orden }, { !it.lugar.destacado }, { it.distancia }))
        resultados.asSequence().map { it.lugar.destino }.distinctBy { it.lat to it.lon }.take(8).toList()
    }

    companion object {
        private var indice: LugaresTrujillo? = null

        suspend fun cargar(ctx: Context) = withContext(Dispatchers.IO) {
            synchronized(this@Companion) {
                indice ?: ctx.assets.open("lugares-trujillo.tsv").bufferedReader().useLines {
                    LugaresTrujillo(it)
                }.also { indice = it }
            }
        }
    }
}
