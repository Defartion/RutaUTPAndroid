package com.example.rutautpnative.data.places

import android.content.Context
import com.example.rutautpnative.data.ConectividadService
import com.example.rutautpnative.data.google.GoogleHTTP
import com.example.rutautpnative.data.google.ServiciosGoogle
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.negocios.EnRuta
import com.example.rutautpnative.data.negocios.LocalRuta
import com.example.rutautpnative.model.CatalogoSedesTrabajo
import com.google.android.gms.maps.model.LatLng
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
    internal suspend fun localesEnRuta(
        recorrido: List<com.google.android.gms.maps.model.LatLng>,
        alAvanzar: (List<EnRuta<LocalRuta>>) -> Unit
    ): Unit = withContext(Dispatchers.IO) {
        if (recorrido.size < 2 || com.example.rutautpnative.data.ConectividadService.soloDatosLocales) return@withContext
        val key = ServiciosGoogle.claveWeb() ?: return@withContext
        val identidad = ServiciosGoogle.identidad() ?: return@withContext
        val acumuladas = com.example.rutautpnative.data.geo.PolylineMatching.distanciasAcumuladas(recorrido)
        val total = acumuladas.lastOrNull() ?: return@withContext
        if (total <= 0) return@withContext
        val cantidad = (kotlin.math.ceil(total / 450).toInt() + 1).coerceIn(2, 24)
        val encontrados = linkedMapOf<String, EnRuta<LocalRuta>>()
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
            val anteriores = encontrados.size
            for (lugar in locales) {
                val punto = com.google.android.gms.maps.model.LatLng(lugar.lat, lugar.lon)
                val proy = com.example.rutautpnative.data.geo.PolylineMatching.proyectarEnShape(punto, recorrido)
                if (proy != null && proy.distanciaM <= 120) {
                    val local = LocalRuta(lugar, google = true)
                    encontrados[local.id] = EnRuta(local, punto, proy.distanciaM, proy.fraccion)
                }
            }
            if (encontrados.size > anteriores) alAvanzar(encontrados.values.sortedBy { it.desvio })
        }
    }
    /** Ayuda cercana de Seguridad (SeguridadZonas de iOS, 206cc2d). */
    enum class CategoriaAyuda(val tipos: List<String>, val textos: List<String>, val radioMetros: Double) {
        // Comisarías y salud por tipo de lugar.
        COMISARIAS(listOf("police"), emptyList(), 5_000.0),
        SALUD(listOf("hospital"), emptyList(), 5_000.0),
        // Las compañías de bomberos de Trujillo no siempre tienen tipo asignado:
        // también se buscan por texto, con más radio porque hay muchas menos.
        BOMBEROS(listOf("fire_station"), listOf("bomberos"), 20_000.0);

        /** La búsqueda por texto también trae tiendas de extintores. */
        fun admite(nombre: String): Boolean {
            if (this != BOMBEROS) return true
            val texto = java.text.Normalizer.normalize(nombre, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
            return "extint" !in texto && "bomber" in texto
        }
    }
    @kotlinx.serialization.Serializable
    data class LugarAyuda(val nombre: String, val direccion: String, val lat: Double, val lon: Double,
                          val telefono: String? = null, val web: String? = null)
    data class ResultadoAyuda(val lugares: List<LugarAyuda>, val directorioLocal: Boolean)

    internal fun leerDirectorioAyuda(texto: String): Map<CategoriaAyuda, List<LugarAyuda>> {
        val datos = Json.parseToJsonElement(texto).jsonObject
        return CategoriaAyuda.entries.associateWith { categoria ->
            Json.decodeFromJsonElement<List<LugarAyuda>>(datos.getValue(categoria.name))
        }
    }

    private val directorioAyuda by lazy {
        requireNotNull(appContext).assets.open("ayuda-trujillo.json").bufferedReader().use {
            leerDirectorioAyuda(it.readText())
        }
    }

    /** Sin clave de Places, sin red o sin resultados se consulta el directorio en el teléfono. */
    suspend fun ayudaCercana(categoria: CategoriaAyuda, centro: LatLng): ResultadoAyuda = withContext(Dispatchers.IO) {
        if (!ConectividadService.soloDatosLocales) {
            val remotos = buscarAyudaGoogle(categoria, centro)
            if (remotos.isNotEmpty()) return@withContext ResultadoAyuda(remotos, directorioLocal = false)
        }
        ensureActive()
        val locales = filtrarAyuda(directorioAyuda.getValue(categoria), categoria, centro)
        ResultadoAyuda(locales, directorioLocal = true)
    }

    private suspend fun buscarAyudaGoogle(categoria: CategoriaAyuda, centro: LatLng): List<LugarAyuda> {
        val key = ServiciosGoogle.claveWeb() ?: return emptyList()
        val identidad = ServiciosGoogle.identidad() ?: return emptyList()
        val cabeceras = mapOf("X-Goog-Api-Key" to key,
            "X-Goog-FieldMask" to "places.displayName,places.formattedAddress,places.location,places.nationalPhoneNumber,places.websiteUri")
        fun circulo(o: kotlinx.serialization.json.JsonObjectBuilder) = o.putJsonObject("circle") {
            putJsonObject("center") { put("latitude", centro.latitude); put("longitude", centro.longitude) }
            put("radius", minOf(categoria.radioMetros, 50_000.0))
        }
        val solicitudes = buildList {
            add("https://places.googleapis.com/v1/places:searchNearby" to buildJsonObject {
                putJsonArray("includedTypes") { categoria.tipos.forEach { add(JsonPrimitive(it)) } }
                put("maxResultCount", 20); put("rankPreference", "DISTANCE")
                put("languageCode", com.example.rutautpnative.ui.idioma.L.codigoGoogle)
                putJsonObject("locationRestriction") { circulo(this) }
            }.toString())
            categoria.textos.forEach { texto ->
                add("https://places.googleapis.com/v1/places:searchText" to buildJsonObject {
                    put("textQuery", texto); put("pageSize", 20)
                    put("languageCode", com.example.rutautpnative.ui.idioma.L.codigoGoogle)
                    putJsonObject("locationBias") { circulo(this) }
                }.toString())
            }
        }
        val encontrados = mutableListOf<LugarAyuda>()
        for ((url, cuerpo) in solicitudes) {
            val r = try { GoogleHTTP.ejecutar(url, identidad, "POST", cuerpo, cabeceras) }
                catch (e: CancellationException) { throw e } catch (_: Exception) { continue }
            if (r.codigo == 401 || r.codigo == 403) break
            if (r.codigo !in 200..299) continue
            encontrados += runCatching { leerLugaresAyuda(r.cuerpo) }.getOrDefault(emptyList())
        }
        return filtrarAyuda(encontrados, categoria, centro)
    }

    internal fun filtrarAyuda(lugares: List<LugarAyuda>, categoria: CategoriaAyuda, centro: LatLng): List<LugarAyuda> {
        val cercanos = lugares.mapNotNull { lugar ->
            if (lugar.nombre.isBlank() || !categoria.admite(lugar.nombre) ||
                lugar.lat !in -90.0..90.0 || lugar.lon !in -180.0..180.0) return@mapNotNull null
            val metros = GTFSRepository.distanciaMetros(centro, LatLng(lugar.lat, lugar.lon))
            if (metros <= categoria.radioMetros) lugar to metros else null
        }.sortedBy { it.second }
        val unicos = mutableListOf<LugarAyuda>()
        for ((l, _) in cercanos) {
            // Las consultas de tipo y de texto repiten lugares.
            val repetido = unicos.any { o ->
                GTFSRepository.distanciaMetros(LatLng(o.lat, o.lon), LatLng(l.lat, l.lon)) < 60
            }
            if (!repetido) unicos += l
            if (unicos.size == 20) break
        }
        return unicos
    }

    internal fun leerLugaresAyuda(texto: String): List<LugarAyuda> =
        Json.parseToJsonElement(texto).jsonObject["places"]?.jsonArray.orEmpty().mapNotNull { value ->
            val obj = value.jsonObject
            val loc = obj["location"]?.jsonObject ?: return@mapNotNull null
            val lat = loc["latitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lon = loc["longitude"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val nombre = obj["displayName"]?.jsonObject?.get("text")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            LugarAyuda(nombre, obj["formattedAddress"]?.jsonPrimitive?.content.orEmpty(), lat, lon,
                obj["nationalPhoneNumber"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() },
                obj["websiteUri"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() })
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
    /** Último recurso al enviar una dirección sin coincidencias. El geocodificador
     * del teléfono puede devolver homónimos de otras ciudades. */
    suspend fun resolverDireccion(texto: String): Sugerencia? = withContext(Dispatchers.IO) {
        if (ConectividadService.soloDatosLocales) return@withContext null
        val ctx = appContext ?: return@withContext null
        val punto = com.example.rutautpnative.data.geo.Geocodificacion.coordenadaDe("$texto, Trujillo, Perú", ctx)
            ?: return@withContext null
        if (!cobertura().contiene(punto.latitude, punto.longitude)) return@withContext null
        Sugerencia(texto, "Trujillo, Perú", punto.latitude, punto.longitude)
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
