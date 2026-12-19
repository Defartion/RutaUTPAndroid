package com.example.rutautpnative.data.directions

import android.content.Context
import com.example.rutautpnative.data.google.ServiciosGoogle
import com.example.rutautpnative.data.google.GoogleHTTP
import com.example.rutautpnative.data.conexion.ConexionInstalacionStore
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

//----Servicio de rutas a pie (Directions API)----
// Calcula la ruta caminando entre dos puntos con la Directions API.
object DirectionsService {

    sealed class Resultado {
        data class Exito(val puntos: List<LatLng>, val distanciaMetros: Int, val usaRedLocal: Boolean = false) : Resultado()
        object RespuestaVacia : Resultado()
        object Error : Resultado()
        object SinConfiguracion : Resultado()
        object NoAutorizado : Resultado()
    }


    @Volatile private var assets: android.content.res.AssetManager? = null
    private val red by lazy {
        runCatching { assets?.open("trujillo-peatonal.bin")?.use { RedPeatonal(it) } }.getOrNull()
    }
    private val recorridos = RouteCalculationCache<Pair<LatLng, LatLng>, Resultado.Exito?>({ it != null })

    suspend fun rutaParaGuia(origen: LatLng, destino: LatLng): Resultado {
        val local = recorridos.get(origen to destino) { red?.ruta(origen, destino) }
        return local ?: rutaPeatonal(origen, destino)
    }

    fun init(context: Context) {
        assets = context.applicationContext.assets
        ServiciosGoogle.init(context)
    }

    private data class Key(val origen: LatLng, val destino: LatLng, val revision: Int, val idioma: String)
    private val cache = RouteCalculationCache<Key, Resultado>({ it is Resultado.Exito })
    suspend fun rutaPeatonal(origen: LatLng, destino: LatLng): Resultado = try {
        if (com.example.rutautpnative.data.ConectividadService.soloDatosLocales) Resultado.Error
        else cache.get(Key(origen, destino, ConexionInstalacionStore.revisionWeb, com.example.rutautpnative.ui.idioma.L.codigoGoogle)) { withTimeout(4_000) { pedir(origen, destino) } }
    } catch (_: TimeoutCancellationException) { Resultado.Error }
      catch (e: CancellationException) { throw e }
      catch (_: Exception) { Resultado.Error }

    private suspend fun pedir(origen: LatLng, destino: LatLng): Resultado = withContext(Dispatchers.IO) {
        val apiKey = ServiciosGoogle.claveWeb() ?: return@withContext Resultado.SinConfiguracion
        val identidad = ServiciosGoogle.identidad() ?: return@withContext Resultado.SinConfiguracion
        val url = "https://maps.googleapis.com/maps/api/directions/json" +
            "?origin=${origen.latitude},${origen.longitude}" +
            "&destination=${destino.latitude},${destino.longitude}" +
            "&mode=walking" +
            "&language=${com.example.rutautpnative.ui.idioma.L.codigoGoogle}" +
            "&key=${java.net.URLEncoder.encode(apiKey, "UTF-8")}"

        try {
            val respuesta = GoogleHTTP.ejecutar(url, identidad)
            if (respuesta.codigo == 401 || respuesta.codigo == 403) return@withContext Resultado.NoAutorizado
            if (respuesta.codigo !in 200..299) return@withContext Resultado.Error
            val texto = respuesta.cuerpo

            val raiz = Json.parseToJsonElement(texto).jsonObject
            if (raiz["status"]?.jsonPrimitive?.content == "REQUEST_DENIED") return@withContext Resultado.NoAutorizado
            if (raiz["status"]?.jsonPrimitive?.content != "OK") return@withContext Resultado.Error

            val routes = raiz["routes"]?.jsonArray
            if (routes.isNullOrEmpty()) return@withContext Resultado.RespuestaVacia

            val primerRoute = routes[0].jsonObject
            val encoded = primerRoute["overview_polyline"]?.jsonObject?.get("points")
                ?.jsonPrimitive?.content ?: return@withContext Resultado.RespuestaVacia

            val puntos = PolylineDecoder.decode(encoded)
            if (puntos.isEmpty()) return@withContext Resultado.Error

            val distancia = primerRoute["legs"]?.jsonArray?.get(0)
                ?.jsonObject?.get("distance")?.jsonObject?.get("value")
                ?.jsonPrimitive?.longOrNull?.toInt() ?: 0

            Resultado.Exito(puntos = puntos, distanciaMetros = distancia)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Resultado.Error }
    }


}

//----PolylineDecoder----
// Decodificador del formato encoded polyline de Google, escrito aquí para no
// agregar una dependencia extra solo por PolyUtil.
object PolylineDecoder {
    fun encode(puntos: List<LatLng>): String = buildString {
        var latAnterior = 0L
        var lonAnterior = 0L
        fun escribir(delta: Long) {
            var valor = if (delta < 0) (delta shl 1).inv() else delta shl 1
            while (valor >= 32) {
                append(((valor and 31) or 32).toInt().plus(63).toChar())
                valor = valor shr 5
            }
            append((valor.toInt() + 63).toChar())
        }
        for (punto in puntos) {
            val lat = kotlin.math.round(punto.latitude * 1e5).toLong()
            val lon = kotlin.math.round(punto.longitude * 1e5).toLong()
            escribir(lat - latAnterior)
            escribir(lon - lonAnterior)
            latAnterior = lat; lonAnterior = lon
        }
    }

    fun decode(encoded: String): List<LatLng> =
        requireNotNull(decodeOrNull(encoded)) { "Polilínea inválida" }

    fun decodeOrNull(encoded: String, maxPoints: Int = Int.MAX_VALUE): List<LatLng>? {
        if (encoded.isEmpty()) return null
        val puntos = mutableListOf<LatLng>()
        var index = 0
        var lat = 0L
        var lng = 0L
        fun delta(): Long? {
            var shift = 0
            var acumulado = 0L
            while (index < encoded.length && shift <= 30) {
                val b = encoded[index++].code - 63
                if (b !in 0..63) return null
                acumulado = acumulado or ((b and 0x1f).toLong() shl shift)
                if (b < 0x20) {
                    return if ((acumulado and 1L) != 0L) (acumulado shr 1).inv() else acumulado shr 1
                }
                shift += 5
            }
            return null
        }
        while (index < encoded.length) {
            if (puntos.size >= maxPoints) return null
            lat += delta() ?: return null
            lng += delta() ?: return null
            if (lat !in -9_000_000L..9_000_000L || lng !in -18_000_000L..18_000_000L) return null
            puntos.add(LatLng(lat / 1e5, lng / 1e5))
        }
        return puntos
    }
}
