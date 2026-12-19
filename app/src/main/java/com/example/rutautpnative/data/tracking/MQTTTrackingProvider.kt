package com.example.rutautpnative.data.tracking

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import com.example.rutautpnative.data.conexion.ConexionInstalacionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID

enum class ProblemaFlota { RECONECTANDO, SIN_POSICIONES, SIN_CONTROL, ALMACENAMIENTO }

/** Receptor del contrato actual: MQTT no implica que un dato sea observado. */
class MQTTTrackingProvider(private val config: MQTTConfiguration, context: android.content.Context? = null) {
    private val _posiciones = MutableStateFlow<List<VehiclePosition>>(emptyList())
    val posiciones: StateFlow<List<VehiclePosition>> = _posiciones.asStateFlow()
    private val _problema = MutableStateFlow<ProblemaFlota?>(null)
    val problema = _problema.asStateFlow()
    private var cliente: MqttAsyncClient? = null
    private val porId = linkedMapOf<String, VehiclePosition>()
    private var corriendo = false
    private var conectando = false
    private var generacion = 0L
    private var foreground = true
    private var demoraMs = 1_000L
    private val reintento = Runnable { activarRecepcion() }
    private var gate = SimulationControlGate()
    private var checkpointDisponible = true
    private val appContext = context?.applicationContext
    private val checkpointFile by lazy {
        val ctx = appContext ?: return@lazy null
        val identity = "v1|${config.host.lowercase(java.util.Locale.ROOT).removeSuffix(".")}|${config.port}|${config.useTLS}"
        val key = java.security.MessageDigest.getInstance("SHA-256").digest(identity.toByteArray()).joinToString("") { "%02x".format(it) }
        android.util.AtomicFile(java.io.File(ctx.noBackupFilesDir, "tracking-control/$key.json"))
    }
    val topic = "rutautp/vehiculos/+/posicion"
    private val sweep = object : Runnable {
        override fun run() { if (corriendo) { refrescar(); handler.postDelayed(this, INTERVALO_BARRIDO_MS) } }
    }
    private val expiration = Runnable { refrescar(reprogramarVencimiento = true) }
    private var publicacionPendiente = false
    private val publicar = Runnable {
        publicacionPendiente = false
        if (corriendo) refrescar()
    }
    init {
        handler.post { restaurarControl() }
    }

    private fun restaurarControl() {
        try {
            val saved = leerCheckpoint()
            require(saved?.valid() != false)
            gate = SimulationControlGate(saved ?: SimulationCheckpoint())
        } catch (_: Exception) { checkpointDisponible = false; gate.invalidate(true) }
    }
    private fun leerCheckpoint(): SimulationCheckpoint? {
        val f = checkpointFile ?: return null
        if (!f.baseFile.exists()) return null
        val bytes = f.openRead().use { input ->
            val buffer = ByteArray(32_769)
            var count = 0
            while (count < buffer.size) {
                val read = input.read(buffer, count, buffer.size - count)
                if (read < 0) break
                count += read
            }
            buffer.copyOf(count)
        }
        require(bytes.size <= 32_768)
        return Json.decodeFromString<SimulationCheckpoint>(bytes.toString(Charsets.UTF_8)).also { require(it.valid()) }
    }
    private fun guardarCheckpoint() = synchronized(checkpointLock) {
        val f = checkpointFile ?: throw IllegalStateException("No hay almacenamiento de control")
        val next = gate.checkpoint
        val old = leerCheckpoint()
        require(next.valid() && old?.valid() != false)
        if (old?.lastControl != null && next.lastControl != null) {
            require(next.lastControl.controlRevision >= old.lastControl.controlRevision)
            if (next.lastControl.controlRevision == old.lastControl.controlRevision) {
                require(next.lastControl.enabled == old.lastControl.enabled && next.lastControl.runId == old.lastControl.runId && next.lastControl.serviceEndsAt == old.lastControl.serviceEndsAt)
            }
        }
        val runs = next.retiredRuns + old?.retiredRuns.orEmpty()
        val merged = next.copy(retiredRuns = runs.sorted().take(256).toSet(), exhausted = next.exhausted || old?.exhausted == true || runs.size > 256)
        require(merged.valid())
        f.baseFile.parentFile?.mkdirs()
        val stream = f.startWrite()
        try { stream.write(Json.encodeToString(SimulationCheckpoint.serializer(), merged).toByteArray()); f.finishWrite(stream) }
        catch (e: Exception) { f.failWrite(stream); throw e }
        require(!merged.exhausted)
        // Importar las revocaciones guardadas por otra instancia, sin restaurar una autorización.
        if (runs != next.retiredRuns) { gate = SimulationControlGate(merged); gate.invalidate(true) }
    }
    fun start() { handler.post { iniciarRecepcion() } }
    fun stop() { handler.post { detenerRecepcion() } }
    fun pausar() { handler.post { pausarRecepcion() } }
    fun reanudar() { handler.post { reanudarRecepcion() } }

    private fun iniciarRecepcion() {
        if (corriendo) return
        corriendo = true
        generacion++
        gate.invalidate()
        handler.post(sweep)
        conectar()
    }
    private fun detenerRecepcion() {
        conectando = false
        corriendo = false
        generacion++
        handler.removeCallbacks(sweep)
        cancelarPublicacion()
        handler.removeCallbacks(reintento)
        handler.removeCallbacks(expiration)
        gate.invalidate()
        porId.clear(); _posiciones.value = emptyList()
        val old = cliente; cliente = null
        try { old?.disconnectForcibly(500); old?.close() } catch (_: Exception) { }
    }
    private fun pausarRecepcion() {
        foreground = false
        handler.removeCallbacks(reintento)
        handler.removeCallbacks(expiration)
        gate.invalidate()
        refrescar()
    }
    private fun reanudarRecepcion() {
        foreground = true
        gate.invalidate()
        activarRecepcion()
    }
    private fun activarRecepcion() {
        handler.removeCallbacks(reintento)
        if (!corriendo || !foreground || conectando) return
        val client = cliente
        if (client != null && client.isConnected) suscribir(client)
        else if (!ConexionInstalacionStore.autorizacionRechazada) conectar()
    }
    // Un único ciclo cubre tanto el primer intento sin red como las desconexiones.
    private fun reintentar() {
        gate.invalidate()
        refrescar()
        handler.removeCallbacks(reintento)
        if (ConexionInstalacionStore.autorizacionRechazada) {
            _problema.value = null
            return
        }
        _problema.value = ProblemaFlota.RECONECTANDO
        if (!corriendo || !foreground) return
        handler.postDelayed(reintento, demoraMs)
        demoraMs = minOf(30_000L, demoraMs * 2)
    }
    private fun suscribir(client: MqttAsyncClient) {
        // Un SUBACK puede aceptar un canal y rechazar el otro (0x80).
        try {
            client.subscribe(arrayOf(VehicleTrackingWire.CONTROL_TOPIC, topic), intArrayOf(1, 1),
                null, object : IMqttActionListener {
                    override fun onSuccess(token: IMqttToken) {
                        val permisos = token.grantedQos
                        handler.post {
                            if (cliente !== client || !client.isConnected) return@post
                            demoraMs = 1_000L
                            _problema.value = when {
                                permisos.getOrNull(1) !in 0..1 -> ProblemaFlota.SIN_POSICIONES
                                permisos.getOrNull(0) !in 0..1 -> ProblemaFlota.SIN_CONTROL
                                !checkpointDisponible -> ProblemaFlota.ALMACENAMIENTO
                                else -> null
                            }
                        }
                    }
                    override fun onFailure(token: IMqttToken?, exception: Throwable?) {
                        handler.post { if (cliente === client) reintentar() }
                    }
                })
        } catch (_: Exception) { reintentar() }
    }
    /** Revalidar caducidad y control antes de reutilizar una posición al cambiar de destino. */
    fun posicionesParaPresentar(entregar: (List<VehiclePosition>) -> Unit) {
        handler.post {
            if (!corriendo || !foreground) return@post
            refrescar()
            entregar(posiciones.value)
        }
    }
    private fun cancelarPublicacion() {
        if (!publicacionPendiente) return
        handler.removeCallbacks(publicar)
        publicacionPendiente = false
    }
    private fun refrescar(reprogramarVencimiento: Boolean = false) {
        cancelarPublicacion()
        val wall = System.currentTimeMillis() / 1000.0
        val uptime = android.os.SystemClock.elapsedRealtime() / 1000.0
        gate.checkTime(wall, uptime)
        porId.entries.removeAll { (_, p) -> VehiclePositionSanitizer.sanitizar(p, wall) == null ||
            (p.dataOrigin != VehicleDataOrigin.OBSERVED && (!foreground || !checkpointDisponible || !gate.permits(p, wall, uptime))) }
        val next = porId.values.sortedBy { it.id }
        if (_posiciones.value != next) _posiciones.value = next
        if (reprogramarVencimiento) {
            handler.removeCallbacks(expiration)
            gate.nextExpiry(wall, uptime)?.let { segundos ->
                handler.postDelayed(expiration, (segundos * 1000).toLong() + 1)
            }
        }
    }
    private fun recibir(topico: String, bytes: ByteArray, retained: Boolean) {
        val wall = System.currentTimeMillis() / 1000.0
        val uptime = android.os.SystemClock.elapsedRealtime() / 1000.0
        if (topico == VehicleTrackingWire.CONTROL_TOPIC) {
            if (!checkpointDisponible) return
            val state = VehicleTrackingWire.control(bytes) ?: run { gate.invalidate(true); refrescar(); return }
            if (gate.receive(state, wall, uptime)) {
                try { guardarCheckpoint() } catch (_: Exception) {
                    checkpointDisponible = false
                    _problema.value = ProblemaFlota.ALMACENAMIENTO
                    gate.invalidate(true)
                }
                if (!foreground) gate.invalidate()
            }
            refrescar(reprogramarVencimiento = true)
            return
        }
        val p = VehicleTrackingWire.position(bytes, topico, retained)?.let { VehiclePositionSanitizer.sanitizar(it, wall) } ?: return
        gate.checkTime(wall, uptime)
        if (p.dataOrigin != VehicleDataOrigin.OBSERVED && (!foreground || !checkpointDisponible || !gate.permits(p, wall, uptime))) return
        val old = porId[p.id]
        if (old != null && p.timestamp <= old.timestamp) return
        porId[p.id] = p
        // Una ráfaga de vehículos comparte el filtrado, la ordenación y el
        // envío a la UI. Los cambios de autorización se aplican de inmediato.
        if (!publicacionPendiente) {
            publicacionPendiente = true
            handler.postDelayed(publicar, 32L)
        }
    }
    private fun conectar() {
        if (!corriendo || conectando || cliente?.isConnected == true) return
        conectando = true
        generacion++
        val token = generacion
        val anterior = cliente; cliente = null
        runCatching { anterior?.close() }
        try {
            val client = MqttAsyncClient(config.endpoint, "rutautp-android-${UUID.randomUUID()}", MemoryPersistence())
            cliente = client
            fun vigente() = corriendo && generacion == token && cliente === client
            client.setCallback(object : MqttCallbackExtended {
                override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                    handler.post {
                        if (!vigente()) return@post
                        conectando = false
                        gate.invalidate(); refrescar()
                        activarRecepcion()
                    }
                }
                override fun connectionLost(cause: Throwable?) { handler.post { if (vigente()) reintentar() } }
                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    if (topic == null || message == null || message.payload.size > 4096) return
                    val bytes = message.payload.copyOf(); val retained = message.isRetained
                    handler.post { if (vigente()) recibir(topic, bytes, retained) }
                }
                override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
            })
            val opciones = MqttConnectOptions().apply {
                userName = config.username; password = config.password.toCharArray()
                isCleanSession = true; isAutomaticReconnect = false; keepAliveInterval = 30
                MQTTTLS.aplicar(this, config, appContext)
            }
            // Con (opciones, listener) Kotlin elige connect(userContext, listener):
            // conecta sin usuario ni contraseña y EMQX responde código 4.
            client.connect(opciones, null, object : IMqttActionListener {
                override fun onSuccess(token: IMqttToken?) { handler.post { if (vigente()) conectando = false } }
                override fun onFailure(token: IMqttToken?, exception: Throwable?) {
                    handler.post {
                        if (!vigente()) return@post
                        conectando = false
                        informarFallo(token = generacion, error = exception)
                    }
                }
            })
        } catch (e: Exception) { conectando = false; informarFallo(token, e) }
    }

    private fun informarFallo(token: Long, error: Throwable?) {
        // La cuenta y su revisión se gestionan en la interfaz.
        principal.post {
            config.informarFallo(error)
            handler.post { if (corriendo && token == generacion) reintentar() }
        }
    }

    companion object {
        const val INTERVALO_BARRIDO_MS = 1_000L
        private val checkpointLock = Any()
        private val principal by lazy { Handler(Looper.getMainLooper()) }
        // Un hilo compartido por proceso. El estado del receptor, las órdenes
        // de ciclo de vida, TLS y los checkpoints pasan por la misma cola.
        private val handler by lazy {
            Handler(HandlerThread("RutaUTP-Flota").apply { start() }.looper)
        }
    }
}
