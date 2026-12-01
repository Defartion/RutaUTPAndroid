package com.example.rutautpnative.data.places

import android.content.Context
import com.example.rutautpnative.data.google.GoogleHTTP
import com.example.rutautpnative.data.google.ServiciosGoogle
import com.example.rutautpnative.model.CatalogoSedesTrabajo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.*

object PlacesService {
    sealed class Resultado {
        data class Exito(val nombre: String, val lat: Double, val lon: Double) : Resultado()
        object SinResultados : Resultado()
        object Error : Resultado()
        object SinConfiguracion : Resultado()
        object NoAutorizado : Resultado()
    }
    data class Sugerencia(val nombre: String, val direccion: String, val lat: Double, val lon: Double)
    sealed class ResultadoSugerencias {
        data class Exito(val sugerencias: List<Sugerencia>) : ResultadoSugerencias()
        object SinResultados : ResultadoSugerencias()
        object Error : ResultadoSugerencias()
        object SinConfiguracion : ResultadoSugerencias()
        object NoAutorizado : ResultadoSugerencias()
    }
    private var appContext: Context? = null
    @Volatile private var area: CoberturaBusqueda? = null
    fun init(context: Context) { appContext = context.applicationContext; ServiciosGoogle.init(context) }
    private fun cobertura(): CoberturaBusqueda = area ?: synchronized(this) {
        area ?: CoberturaBusqueda.desdeGTFS(requireNotNull(appContext).assets.open("gtfs/stops.txt").bufferedReader().use { it.readText() },
            CatalogoSedesTrabajo.todas.map { it.lat to it.lon }).also { area = it }
    }
    internal fun solicitud(consulta: String, area: CoberturaBusqueda): String = buildJsonObject {
        put("textQuery", consulta); put("languageCode", com.example.rutautpnative.ui.idioma.L.codigoGoogle); put("pageSize", 5)
        putJsonObject("locationRestriction") { putJsonObject("rectangle") {
            putJsonObject("low") { put("latitude",area.sur); put("longitude",area.oeste) }
            putJsonObject("high") { put("latitude",area.norte); put("longitude",area.este) }
        } }
    }.toString()
    private sealed class Consulta {
        data class Lugares(val lista: List<Sugerencia>) : Consulta()
        object FaltaConfiguracion : Consulta()
        object Autorizacion : Consulta()
        object Fallo : Consulta()
    }
    private suspend fun consultar(texto: String): Consulta {
        val key = ServiciosGoogle.claveWeb() ?: return Consulta.FaltaConfiguracion
        val identidad = ServiciosGoogle.identidad() ?: return Consulta.FaltaConfiguracion
        val area = cobertura()
        val r = GoogleHTTP.ejecutar("https://places.googleapis.com/v1/places:searchText", identidad, "POST", solicitud(texto,area),
            mapOf("X-Goog-Api-Key" to key, "X-Goog-FieldMask" to "places.displayName,places.formattedAddress,places.location"))
        if (r.codigo == 401 || r.codigo == 403) return Consulta.Autorizacion
        if (r.codigo !in 200..299) return Consulta.Fallo
        return Consulta.Lugares(leerLugares(r.cuerpo, area))
    }

    /** Locales de comida del proveedor, sin cupones ni promociones inventadas. */
    suspend fun localesEnRuta(recorrido: List<com.google.android.gms.maps.model.LatLng>): List<Sugerencia> = withContext(Dispatchers.IO) {
        if (recorrido.size < 2 || com.example.rutautpnative.data.ConectividadService.soloDatosLocales) return@withContext emptyList()
        val key = ServiciosGoogle.claveWeb() ?: return@withContext emptyList()
        val identidad = ServiciosGoogle.identidad() ?: return@withContext emptyList()
        val acumuladas = com.example.rutautpnative.data.geo.PolylineMatching.distanciasAcumuladas(recorrido)
        val total = acumuladas.lastOrNull() ?: return@withContext emptyList()
        if (total <= 0) return@withContext emptyList()
        val cantidad = (kotlin.math.ceil(total / 450).toInt() + 1).coerceIn(2, 24)
        val encontrados = linkedMapOf<String, Sugerencia>()
        for (i in 0 until cantidad) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val centro = com.example.rutautpnative.data.geo.PolylineMatching.puntoEnFraccion(recorrido, acumuladas, i.toDouble() / (cantidad - 1), total)
            val body = buildJsonObject {
                putJsonArray("includedTypes") { listOf("restaurant", "cafe", "bakery", "meal_takeaway").forEach { add(JsonPrimitive(it)) } }
                put("maxResultCount", 20); put("rankPreference", "DISTANCE")
                putJsonObject("locationRestriction") { putJsonObject("circle") {
                    putJsonObject("center") { put("latitude", centro.latitude); put("longitude", centro.longitude) }
                    put("radius", (total / (cantidad - 1) * .75).coerceIn(250.0, 1000.0))
                } }
            }.toString()
            val respuesta = try {
                GoogleHTTP.ejecutar("https://places.googleapis.com/v1/places:searchNearby", identidad, "POST", body,
                    mapOf("X-Goog-Api-Key" to key, "X-Goog-FieldMask" to "places.displayName,places.formattedAddress,places.location"))
            } catch (e: CancellationException) { throw e } catch (_: Exception) { continue }
            if (respuesta.codigo in listOf(401, 403, 429)) break
            if (respuesta.codigo !in 200..299) continue
            val locales = runCatching { leerLugares(respuesta.cuerpo, cobertura(), 20) }.getOrDefault(emptyList())
            for (lugar in locales) {
                val punto = com.google.android.gms.maps.model.LatLng(lugar.lat, lugar.lon)
                val proy = com.example.rutautpnative.data.geo.PolylineMatching.proyectarEnShape(punto, recorrido)
                if (proy != null && proy.distanciaM <= 120) encontrados["${lugar.nombre}|${lugar.lat}|${lugar.lon}"] = lugar
            }
        }
        encontrados.values.toList().take(30)
    }
    internal fun leerLugares(texto: String, area: CoberturaBusqueda, limite: Int = 5): List<Sugerencia> {
        val lugares = Json.parseToJsonElement(texto).jsonObject["places"]?.jsonArray.orEmpty()
        return lugares.mapNotNull { value ->
            val obj=value.jsonObject
            val loc=obj["location"]?.jsonObject ?: return@mapNotNull null
            val lat=loc["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon=loc["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            if (!area.contiene(lat,lon)) return@mapNotNull null
            val nombre=obj["displayName"]?.jsonObject?.get("text")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Sugerencia(nombre,obj["formattedAddress"]?.jsonPrimitive?.content.orEmpty(),lat,lon)
        }.take(limite)
    }
    suspend fun buscarTexto(consulta: String): Resultado = withContext(Dispatchers.IO) {
        try { when (val r=consultar(consulta)) {
            is Consulta.Lugares -> r.lista.firstOrNull()?.let { Resultado.Exito(it.nombre,it.lat,it.lon) } ?: Resultado.SinResultados
            Consulta.FaltaConfiguracion -> Resultado.SinConfiguracion
            Consulta.Autorizacion -> Resultado.NoAutorizado
            Consulta.Fallo -> Resultado.Error
        } } catch (e: CancellationException) { throw e } catch (_: Exception) { Resultado.Error }
    }
    suspend fun buscarSugerencias(consulta: String): ResultadoSugerencias = withContext(Dispatchers.IO) {
        try { when (val r=consultar(consulta)) {
            is Consulta.Lugares -> if (r.lista.isEmpty()) ResultadoSugerencias.SinResultados else ResultadoSugerencias.Exito(r.lista)
            Consulta.FaltaConfiguracion -> ResultadoSugerencias.SinConfiguracion
            Consulta.Autorizacion -> ResultadoSugerencias.NoAutorizado
            Consulta.Fallo -> ResultadoSugerencias.Error
        } } catch (e: CancellationException) { throw e } catch (_: Exception) { ResultadoSugerencias.Error }
    }
}
