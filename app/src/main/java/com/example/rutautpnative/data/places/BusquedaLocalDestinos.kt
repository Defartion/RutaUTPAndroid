package com.example.rutautpnative.data.places

import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta.Companion.normalizar
import com.example.rutautpnative.data.gtfs.ParaderoGTFS
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.places.PlacesService.Sugerencia
import com.example.rutautpnative.ui.idioma.L
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BusquedaLocalDestinos {
    private class Indice(val rutas: List<RutaGTFS>) {
        val calles = rutas.asSequence().flatMap { it.paraderos }.distinctBy { it.id }
            .filter { it.nombre.isNotBlank() }.groupBy { it.nombre }
            .map { (nombre, paradas) -> normalizar(nombre) to paradas }
    }

    private var indice: Indice? = null

    @Synchronized
    private fun indiceDe(rutas: List<RutaGTFS>): Indice =
        indice?.takeIf { it.rutas === rutas } ?: Indice(rutas).also { indice = it }

    suspend fun preparar(rutas: List<RutaGTFS>) = withContext(Dispatchers.Default) {
        indiceDe(rutas)
        Unit
    }

    fun frecuentes(texto: String, lugares: List<Sugerencia>): List<Sugerencia> {
        val consulta = normalizar(texto)
        if (consulta.isBlank()) return emptyList()
        val palabras = consulta.split(' ')
        return lugares.filter { lugar ->
            val nombre = normalizar(lugar.nombre + " " + lugar.direccion)
            palabras.all { it in nombre }
        }.sortedBy {
            val nombre = normalizar(it.nombre)
            when {
                nombre == consulta -> 0
                nombre.startsWith(consulta) -> 1
                else -> 2
            }
        }.distinctBy { it.lat to it.lon }.take(4)
    }

    suspend fun paraderos(texto: String, referencia: LatLng): List<Sugerencia> = withContext(Dispatchers.Default) {
        val consulta = normalizar(texto)
        if (consulta.isBlank()) return@withContext emptyList()
        val palabras = consulta.split(' ')
        data class Coincidencia(val parada: ParaderoGTFS, val prefijo: Boolean, val metros: Double)
        // Una fila por calle, con la parada más próxima. No recalcular
        // distancias ni normalizar durante cada comparación del ordenamiento.
        indiceDe(GTFSRepository.rutas()).calles.mapNotNull { (nombre, paradas) ->
            if (!palabras.all { it in nombre }) return@mapNotNull null
            val prefijo = nombre.startsWith(consulta)
            paradas.asSequence().map { Coincidencia(it, prefijo, GTFSRepository.distanciaMetros(referencia, it.coordinate)) }
                .minByOrNull { it.metros }
        }.sortedWith(compareBy({ !it.prefijo }, { it.metros })).take(6).map {
            val p = it.parada
            Sugerencia(p.nombre, L.t("Paradero", "Stop"), p.lat, p.lon)
        }
    }

    suspend fun buscar(texto: String, referencia: LatLng): List<Sugerencia> {
        val lugares = LugaresStore.cargar().mapNotNull { lugar ->
            val lat = lugar.lat ?: return@mapNotNull null
            val lon = lugar.lon ?: return@mapNotNull null
            Sugerencia(lugar.nombre, lugar.direccion, lat, lon)
        }
        return (frecuentes(texto, lugares) + paraderos(texto, referencia)).take(6)
    }
}
