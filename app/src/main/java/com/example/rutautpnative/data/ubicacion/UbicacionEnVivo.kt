package com.example.rutautpnative.data.ubicacion

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.rutautpnative.BuildConfig
import com.example.rutautpnative.data.tracking.PassiveTrackingCoordinator
import com.example.rutautpnative.ui.idioma.L
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL

//----Ubicación en vivo durante el viaje (UbicacionEnVivo de iOS e9de001)----
// Las credenciales viven solo durante el viaje: el destinatario recibe
// únicamente la de lectura, en el fragmento del enlace. La sesión se cierra al
// terminar el viaje, al vencer el tiempo elegido, al quitar el permiso de
// ubicación o al tocar «Dejar de compartir»; entonces se revoca en el servicio.
// El servicio se configura con RUTA_UBICACION_URL (local.properties); sin él
// solo se puede enviar un punto fijo de Google Maps.
object UbicacionEnVivo {
    @Serializable
    data class Sesion(val reader: String, internal val writer: String, val expires: Double) {
        val finMs: Long get() = (expires * 1000).toLong()
    }

    var sesion by mutableStateOf<Sesion?>(null)
        private set
    var iniciando by mutableStateOf(false)
        private set
    var sinConexion by mutableStateOf(false)
        private set
    var puntoEnviado by mutableStateOf<Location?>(null)
        private set
    var aviso by mutableStateOf<String?>(null)

    /** Servicio HTTPS sin credenciales, consulta ni ruta; null si no está configurado. */
    val origen: URI? by lazy {
        runCatching { URI(BuildConfig.RUTA_UBICACION_URL.trim()) }.getOrNull()?.takeIf {
            it.scheme == "https" && !it.host.isNullOrEmpty() && it.userInfo == null && it.query == null &&
                it.fragment == null && (it.path.isNullOrEmpty() || it.path == "/")
        }
    }

    val enlace: String?
        get() {
            val origen = origen ?: return null
            val actual = sesion?.takeIf { it.finMs > System.currentTimeMillis() } ?: return null
            return base(origen) + "/ubicacion#" + actual.reader
        }

    private const val PRECISION_M = 5000f
    private const val ANTIGUEDAD_MS = 45_000L
    private val json = Json { ignoreUnknownKeys = true }
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var intento = 0L
    private val trabajos = mutableListOf<Job>()
    private var ultimoPunto: Location? = null
    private var appContext: Context? = null
    private val receptor = object : LocationCallback() {
        override fun onLocationResult(resultado: LocationResult) {
            resultado.lastLocation?.let { lugar ->
                if (UbicacionPuntual.vigente(lugar, ANTIGUEDAD_MS, PRECISION_M) &&
                    lugar.elapsedRealtimeNanos >= (ultimoPunto?.elapsedRealtimeNanos ?: Long.MIN_VALUE)) ultimoPunto = lugar
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun iniciar(ctx: Context, minutos: Int, puntoInicial: Location?): String? {
        val origen = origen ?: return null
        if (iniciando || sesion != null || !LocationService.estaAutorizado) return null
        val id = ++intento
        val viaje = PassiveTrackingCoordinator.viajeIniciadoEn.value
        appContext = ctx.applicationContext
        iniciando = true
        aviso = null
        try {
            esperarServicio(origen, id)
            if (intento != id || !LocationService.estaAutorizado) return null
            // La lectura que se mostró al abrir la hoja puede haber caducado durante el arranque.
            val punto = puntoInicial?.takeIf { UbicacionPuntual.vigente(it, ANTIGUEDAD_MS, PRECISION_M) }
                ?: UbicacionPuntual.lectura(ctx, precisionM = PRECISION_M)
            if (intento != id || !LocationService.estaAutorizado) return null
            if (punto == null) {
                aviso = L.t("Aún no hay una ubicación reciente.", "A recent location is not available yet.")
                return null
            }
            val datos = buildJsonObject { datos(punto).forEach { (k, v) -> put(k, v) }; put("duration", minutos * 60) }
            val nueva = json.decodeFromString<Sesion>(solicitar(origen, "POST", datos = datos))
            if (intento != id || !LocationService.estaAutorizado || nueva.finMs <= System.currentTimeMillis()) {
                revocar(origen, nueva)
                return null
            }
            sesion = nueva
            puntoEnviado = punto
            ultimoPunto = punto
            runCatching {
                LocationServices.getFusedLocationProviderClient(ctx.applicationContext).requestLocationUpdates(
                    LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000).build(), receptor, Looper.getMainLooper())
            }
            trabajos += alcance.launch {
                // Cada 10 s se envía la última lectura válida.
                while (isActive && intento == id) {
                    delay(10_000)
                    if (intento != id) return@launch
                    actualizar(origen, nueva, id)
                }
            }
            trabajos += alcance.launch {
                delay((nueva.finMs - System.currentTimeMillis()).coerceAtLeast(0))
                if (intento == id) detener()
            }
            trabajos += alcance.launch {
                // Termina con el viaje: el enlace es solo para este viaje.
                PassiveTrackingCoordinator.viajeIniciadoEn.collect { if (it != viaje && intento == id) detener() }
            }
            return enlace
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (intento == id) aviso = L.t("No se pudo crear el enlace. Revisa tu conexión y vuelve a intentar.",
                "Couldn’t create the link. Check your connection and try again.")
            return null
        } finally {
            if (intento == id) iniciando = false
        }
    }

    fun detener() {
        intento++
        trabajos.forEach { it.cancel() }
        trabajos.clear()
        appContext?.let { runCatching { LocationServices.getFusedLocationProviderClient(it).removeLocationUpdates(receptor) } }
        val anterior = sesion
        sesion = null
        ultimoPunto = null
        puntoEnviado = null
        iniciando = false
        sinConexion = false
        aviso = null
        val origen = origen
        if (anterior != null && origen != null) revocar(origen, anterior)
    }

    private suspend fun actualizar(origen: URI, actual: Sesion, id: Long) {
        if (actual.finMs <= System.currentTimeMillis() || !LocationService.estaAutorizado) { detener(); return }
        val punto = ultimoPunto?.takeIf { UbicacionPuntual.vigente(it, ANTIGUEDAD_MS, PRECISION_M) }
        val datos = buildJsonObject { punto?.let { datos(it).forEach { (k, v) -> put(k, v) } } }
        try {
            solicitar(origen, "PUT", clave = actual.writer, datos = datos)
            if (intento == id) {
                if (punto != null && punto.time != puntoEnviado?.time) puntoEnviado = punto
                sinConexion = false
            }
        } catch (e: ErrorHttp) {
            if (intento != id) return
            if (e.codigo == 410) {
                detener()
                aviso = L.t("Este enlace ha finalizado.", "This link has ended.")
            } else sinConexion = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (intento == id) sinConexion = true
        }
    }

    /** El GPS ya está detenido. Reintenta el borrado si se perdió la conexión. */
    private fun revocar(origen: URI, sesion: Sesion) {
        alcance.launch {
            for (pausa in listOf(0L, 3_000L, 12_000L)) {
                delay(pausa)
                try {
                    solicitar(origen, "DELETE", clave = sesion.writer)
                    return@launch
                } catch (e: ErrorHttp) {
                    if (e.codigo == 410) return@launch
                } catch (_: Exception) {
                }
            }
        }
    }

    /** El GET sin credenciales devuelve 410 en JSON cuando la API está lista.
     *  Esperar con una lectura permite reintentar sin enviar coordenadas ni
     *  duplicar el POST mientras el alojamiento despierta. */
    private suspend fun esperarServicio(origen: URI, id: Long) {
        val limite = System.currentTimeMillis() + 90_000
        while (System.currentTimeMillis() < limite) {
            currentCoroutineContext().ensureActive()
            if (intento != id || !LocationService.estaAutorizado) throw CancellationException()
            val restante = (limite - System.currentTimeMillis()).coerceIn(1_000, 12_000).toInt()
            try {
                val (codigo, tipo) = withContext(Dispatchers.IO) {
                    val conexion = abrir(origen, "GET", restante).apply { setRequestProperty("Accept", "application/json") }
                    try { conexion.responseCode to conexion.contentType.orEmpty() } finally { conexion.disconnect() }
                }
                if (codigo == 410 && tipo.startsWith("application/json")) return
                // Mientras inicia, el alojamiento puede responder con una página de espera.
                val paginaDeEspera = codigo in 200..299 && tipo.startsWith("text/html")
                if (!paginaDeEspera && codigo !in listOf(408, 502, 503, 504)) throw ErrorHttp(codigo)
            } catch (_: SocketTimeoutException) {
                // Durante el arranque puede agotarse el plazo de una consulta individual.
            }
            delay(2_000)
        }
        throw IOException("tiempo agotado")
    }

    private class ErrorHttp(val codigo: Int) : Exception()

    private suspend fun solicitar(origen: URI, metodo: String, clave: String? = null, datos: JsonObject? = null): String =
        withContext(Dispatchers.IO) {
            val conexion = abrir(origen, metodo, 8_000)
            try {
                clave?.let { conexion.setRequestProperty("Authorization", "Bearer $it") }
                if (datos != null) {
                    conexion.doOutput = true
                    conexion.setRequestProperty("Content-Type", "application/json")
                    conexion.outputStream.use { it.write(datos.toString().toByteArray()) }
                }
                val codigo = conexion.responseCode
                if (codigo !in 200..299) throw ErrorHttp(codigo)
                conexion.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conexion.disconnect()
            }
        }

    /** Una redirección nunca debe reenviar una posición o su credencial a otro host. */
    private fun abrir(origen: URI, metodo: String, plazoMs: Int): HttpURLConnection =
        (URL(base(origen) + "/api/ubicacion").openConnection() as HttpURLConnection).apply {
            requestMethod = metodo
            instanceFollowRedirects = false
            useCaches = false
            connectTimeout = plazoMs
            readTimeout = plazoMs
        }

    private fun base(origen: URI): String = origen.toString().trimEnd('/')

    private fun datos(lugar: Location): Map<String, Double> = mapOf(
        "latitude" to lugar.latitude, "longitude" to lugar.longitude,
        "accuracy" to lugar.accuracy.toDouble(), "timestamp" to lugar.time / 1000.0)
}
