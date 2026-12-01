package com.example.rutautpnative.data.places

import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta
import com.example.rutautpnative.ui.idioma.L
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BusquedaLocalDestinos {
    suspend fun buscar(texto: String, referencia: LatLng): List<PlacesService.Sugerencia> = withContext(Dispatchers.Default) {
        val consulta = IndiceBusquedaRuta.normalizar(texto)
        val palabras = consulta.split(' ').filter { it.isNotBlank() }
        if (palabras.isEmpty()) return@withContext emptyList()
        fun coincide(texto: String): Boolean {
            val normalizado = IndiceBusquedaRuta.normalizar(texto)
            return palabras.all { it in normalizado }
        }
        val guardados = LugaresStore.cargar().mapNotNull { lugar ->
            val lat = lugar.lat ?: return@mapNotNull null
            val lon = lugar.lon ?: return@mapNotNull null
            if (!coincide("${lugar.nombre} ${lugar.direccion}")) return@mapNotNull null
            PlacesService.Sugerencia(lugar.nombre, lugar.direccion, lat, lon)
        }.sortedBy { !IndiceBusquedaRuta.normalizar(it.nombre).startsWith(consulta) }.take(3)
        val paraderos = GTFSRepository.rutas().flatMap { it.paraderos }.distinctBy { it.id }
            .filter { it.nombre.isNotBlank() && coincide(it.nombre) }
            .sortedWith(compareBy({ !IndiceBusquedaRuta.normalizar(it.nombre).startsWith(consulta) },
                { GTFSRepository.distanciaMetros(referencia, it.coordinate) }))
            .take(6 - guardados.size)
            .map { PlacesService.Sugerencia(it.nombre, L.t("Paradero", "Stop"), it.lat, it.lon) }
        guardados + paraderos
    }
}
