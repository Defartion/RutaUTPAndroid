package com.example.rutautpnative.data.negocios

import android.content.Context
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.model.CatalogoNegocios
import com.example.rutautpnative.model.Negocio
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import com.example.rutautpnative.data.places.LugaresTrujillo
import com.example.rutautpnative.ui.components.cuponVigente

//----Servicio de negocios promocionados----
// Carga el catálogo UNA sola vez desde assets y lo mantiene en caché
// (mismo patrón singleton que GTFSRepository). Si el archivo falta o está
// corrupto, degrada en silencio a un catálogo vacío (igual que iOS).
object NegociosService {

    private const val ARCHIVO = "negocios_promocionados.json"

    private var appContext: Context? = null
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cache: List<Negocio>? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private suspend fun cargar(): List<Negocio> {
        cache?.let { return it }
        return withContext(Dispatchers.IO) {
            val lista = try {
                val ctx = appContext ?: return@withContext emptyList<Negocio>()
                val texto = ctx.assets.open(ARCHIVO).bufferedReader().use { it.readText() }
                json.decodeFromString<CatalogoNegocios>(texto).negocios
            } catch (e: Exception) {
                emptyList() // degradación silenciosa
            }
            cache = lista
            lista
        }
    }

    //----Todo el catálogo----
    suspend fun todos(): List<Negocio> = cargar()

    internal suspend fun promociones(recorrido: List<LatLng>) = withContext(Dispatchers.Default) {
        cercanosAlTrazo(recorrido, cargar().filter { it.cupon?.let { c -> cuponVigente(c.vence) } == true },
            180.0) { LatLng(it.latitud, it.longitud) }
    }

    internal suspend fun locales(recorrido: List<LatLng>): List<EnRuta<LocalRuta>> {
        val ctx = appContext ?: return emptyList()
        val indice = try { LugaresTrujillo.cargar(ctx) } catch (_: java.io.IOException) { return emptyList() }
        return withContext(Dispatchers.Default) {
            cercanosAlTrazo(recorrido, indice.comercios, 120.0) { (lugar, _) -> LatLng(lugar.lat, lugar.lon) }
                .map { (datos, punto, distancia, avance) ->
                    EnRuta(LocalRuta(datos.first, datos.second), punto, distancia, avance)
                }
        }
    }

    suspend fun enRuta(recorrido: List<LatLng>, limite: Int = 12): List<Negocio> {
        val seleccionados = mutableListOf<Negocio>()
        for ((negocio, punto) in promociones(recorrido)) {
            if (seleccionados.size >= limite) break
            if (seleccionados.none { GTFSRepository.distanciaMetros(LatLng(it.latitud, it.longitud), punto) < 80 }) {
                seleccionados.add(negocio)
            }
        }
        return seleccionados
    }

    //----Los más cercanos a un origen, dentro de un radio----
    // Filtra por radio, ordena por distancia, limita cantidad.
    suspend fun cerca(origen: LatLng, radioMetros: Double = 600.0, limite: Int = 5): List<Negocio> {
        return cargar()
            .filter { GTFSRepository.distanciaMetros(origen, LatLng(it.latitud, it.longitud)) <= radioMetros }
            .sortedBy { GTFSRepository.distanciaMetros(origen, LatLng(it.latitud, it.longitud)) }
            .take(limite)
    }

}
