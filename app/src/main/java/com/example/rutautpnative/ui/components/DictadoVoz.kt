package com.example.rutautpnative.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Dictado por voz para la descripción de un reporte (DictadoVoz de iOS a6e75ab)----
// El micrófono escucha solo mientras la persona lo pide y el texto aparece en el
// campo en vivo, añadido al final de lo ya escrito. Usa el reconocimiento de
// Android en el idioma de la app; si el teléfono tiene el paquete de idioma, el
// audio no sale del dispositivo. Se detiene al tocar de nuevo, al callar, al
// llegar al límite de caracteres, al tocar el campo para escribir, al salir de la
// pantalla o al pasar la app a segundo plano.
class DictadoVoz(private val contexto: Context) {
    enum class Estado { INACTIVO, PREPARANDO, ESCUCHANDO }

    var estado by mutableStateOf(Estado.INACTIVO)
        private set
    /** Último problema, listo para mostrar. Se limpia al volver a intentar. */
    var aviso by mutableStateOf<String?>(null)
        private set
    val escuchando: Boolean get() = estado == Estado.ESCUCHANDO

    private var reconocedor: SpeechRecognizer? = null
    private var textoBase = ""
    private var limite = 0
    private var huboTexto = false
    private var alTranscribir: ((String) -> Unit)? = null
    private val principal = Handler(Looper.getMainLooper())
    private val porSilencio = Runnable { detener() }

    fun alternar(texto: String, limite: Int, alTranscribir: (String) -> Unit) {
        if (estado == Estado.INACTIVO) iniciar(texto, limite, alTranscribir) else detener()
    }

    fun iniciar(texto: String, limite: Int, alTranscribir: (String) -> Unit) {
        if (estado != Estado.INACTIVO) return
        aviso = null
        if (texto.length >= limite) {
            aviso = L.t("La descripción ya llegó al límite de caracteres.", "The description has already reached the character limit.")
            return
        }
        if (ContextCompat.checkSelfPermission(contexto, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            avisarSinPermiso()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(contexto)) {
            aviso = noDisponible()
            return
        }
        textoBase = texto
        this.limite = limite
        this.alTranscribir = alTranscribir
        huboTexto = false
        val nuevo = runCatching { SpeechRecognizer.createSpeechRecognizer(contexto) }.getOrNull()
        if (nuevo == null) {
            aviso = noDisponible()
            return
        }
        reconocedor = nuevo
        estado = Estado.PREPARANDO
        nuevo.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (reconocedor !== nuevo) return
                estado = Estado.ESCUCHANDO
                AppHaptics.impacto()
                reiniciarEsperaSilencio()
            }
            override fun onPartialResults(partialResults: Bundle?) = recibir(nuevo, partialResults, final = false)
            override fun onResults(results: Bundle?) = recibir(nuevo, results, final = true)
            override fun onError(error: Int) {
                if (reconocedor !== nuevo) return
                terminar(when {
                    huboTexto -> null
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> textoSinPermiso()
                    error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        L.t("No se entendió el audio. Vuelve a intentarlo.", "The audio wasn't clear. Try again.")
                    else -> noDisponible()
                })
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, idiomaReconocimiento())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        runCatching { nuevo.startListening(intent) }.onFailure { terminar(noDisponible()) }
    }

    /** Deja de escuchar. Lo ya dictado se queda en el campo. */
    fun detener() {
        if (estado == Estado.INACTIVO) return
        terminar(null)
    }

    fun avisarSinPermiso() {
        aviso = textoSinPermiso()
    }

    private fun recibir(origen: SpeechRecognizer, resultados: Bundle?, final: Boolean) {
        if (reconocedor !== origen) return
        val texto = resultados?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        if (texto.isNotEmpty()) {
            huboTexto = true
            val completo = componer(texto)
            if (completo.length >= limite) {
                alTranscribir?.invoke(completo.take(limite))
                terminar(L.t("Llegaste al límite de caracteres.", "You reached the character limit."))
                return
            }
            alTranscribir?.invoke(completo)
            reiniciarEsperaSilencio()
        }
        if (final) terminar(if (huboTexto) null else L.t("No se entendió el audio. Vuelve a intentarlo.", "The audio wasn't clear. Try again."))
    }

    /** Añade lo dictado a lo que ya estaba escrito. */
    private fun componer(transcripcion: String): String {
        val ultimo = textoBase.lastOrNull() ?: return transcripcion
        return textoBase + (if (ultimo.isWhitespace()) "" else " ") + transcripcion
    }

    private fun reiniciarEsperaSilencio() {
        principal.removeCallbacks(porSilencio)
        principal.postDelayed(porSilencio, ESPERA_SILENCIO_MS)
    }

    private fun terminar(nuevo: String?) {
        val estabaEscuchando = estado == Estado.ESCUCHANDO
        principal.removeCallbacks(porSilencio)
        reconocedor?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }
        reconocedor = null
        alTranscribir = null
        estado = Estado.INACTIVO
        aviso = nuevo
        if (estabaEscuchando) AppHaptics.impacto()
    }

    private fun idiomaReconocimiento(): String = when (val codigo = L.codigo) {
        // Español de Perú; el servicio cae a otra variante si no lo tiene.
        "es" -> "es-PE"
        "zh-Hans" -> "zh-CN"
        else -> codigo
    }

    private fun noDisponible() = L.t("El dictado no está disponible ahora. Inténtalo más tarde o escribe la descripción.",
        "Dictation isn't available right now. Try again later or type the description.")

    private fun textoSinPermiso() = L.t("Permite el micrófono para dictar en los ajustes de la app.",
        "Allow the microphone in the app settings to dictate.")

    companion object {
        /** Sin texto nuevo durante este tiempo, el dictado se detiene solo. */
        private const val ESPERA_SILENCIO_MS = 8_000L
    }
}

/** Dictado ligado a la pantalla: se detiene al salir de ella o al pasar la app
 *  a segundo plano. */
@Composable
fun rememberDictadoVoz(): DictadoVoz {
    val contexto = LocalContext.current
    val dictado = remember(contexto) { DictadoVoz(contexto.applicationContext) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(ciclo, dictado) {
        val observador = LifecycleEventObserver { _, evento -> if (evento == Lifecycle.Event.ON_PAUSE) dictado.detener() }
        ciclo.addObserver(observador)
        onDispose { ciclo.removeObserver(observador); dictado.detener() }
    }
    return dictado
}

/** Botón «Dictar» con su estado, y el aviso si algo falló. Pide el micrófono
 *  la primera vez. */
@Composable
fun FilaDictado(dictado: DictadoVoz, texto: String, limite: Int, alTranscribir: (String) -> Unit) {
    val contexto = LocalContext.current
    val foco = LocalFocusManager.current
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) dictado.iniciar(texto, limite, alTranscribir) else dictado.avisarSinPermiso()
    }
    val vertical = LocalDensity.current.fontScale >= 1.5f
    val boton: @Composable () -> Unit = {
        OutlinedButton(
            onClick = {
                // Se dicta sin teclado: si estaba abierto, se cierra.
                foco.clearFocus()
                when {
                    dictado.estado != DictadoVoz.Estado.INACTIVO -> dictado.detener()
                    ContextCompat.checkSelfPermission(contexto, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                        dictado.iniciar(texto, limite, alTranscribir)
                    else -> permiso.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            enabled = dictado.estado != DictadoVoz.Estado.PREPARANDO,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, if (dictado.escuchando) AppError else AcentoInterfaz),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (dictado.escuchando) AppError else AcentoInterfaz),
            modifier = Modifier.semantics {
                contentDescription = if (dictado.escuchando) L.t("Detener dictado", "Stop dictation") else L.t("Dictar descripción", "Dictate description")
            }
        ) {
            Icon(if (dictado.escuchando) Icons.Filled.Stop else Icons.Filled.Mic, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (dictado.escuchando) L.t("Detener", "Stop") else L.t("Dictar", "Dictate"), style = BodySmMedium)
        }
    }
    val estado: @Composable () -> Unit = {
        when (dictado.estado) {
            DictadoVoz.Estado.ESCUCHANDO -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.GraphicEq, null, tint = AppError, modifier = Modifier.size(18.dp))
                Text(L.t("Escuchando…", "Listening…"), style = BodyXs, color = OnSurfaceVariant)
            }
            DictadoVoz.Estado.PREPARANDO -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            DictadoVoz.Estado.INACTIVO -> Text(L.t("Habla y lo escribimos por ti. Para escribir, toca el campo.",
                "Speak and we'll type it for you. To type, tap the field."), style = BodyXs, color = OnSurfaceVariant)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (vertical) {
            boton(); estado()
        } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            boton(); Box(Modifier.weight(1f)) { estado() }
        }
        dictado.aviso?.let { Text(it, style = BodyXs, color = AppError) }
    }
}

/** Descripción de un reporte: contador, campo con borde rojo mientras se dicta,
 *  dictado y frases rápidas (CampoDescripcionReporte de iOS). */
@Composable
fun CampoDescripcionDictada(
    descripcion: String,
    onCambio: (String) -> Unit,
    placeholder: String,
    limite: Int = 200,
    opcional: Boolean = false,
    sugerencias: List<String> = emptyList()
) {
    val dictado = rememberDictadoVoz()
    val restantes = limite - descripcion.length
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("Descripción", "Description"), style = HeadlineXs, color = OnSurface, modifier = Modifier.semantics { heading() })
            if (opcional) Text(L.t("Opcional", "Optional"), style = BodyXs, color = OnSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text("$restantes", style = LabelCapsSm, color = if (restantes <= 20) AppError else OnSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = L.f("{0} caracteres restantes", "{0} characters left", restantes.toString()) })
        }
        OutlinedTextField(
            value = descripcion,
            onValueChange = { onCambio(it.take(limite)) },
            placeholder = { Text(placeholder, style = BodySm) },
            minLines = 4, maxLines = 7,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                // Mientras se dicta, el borde indica que el micrófono escucha.
                unfocusedBorderColor = if (dictado.escuchando) AppError else OutlineVariant,
                unfocusedContainerColor = SuperficieAgrupada, focusedContainerColor = SuperficieAgrupada),
            modifier = Modifier.fillMaxWidth()
                // Tocar el campo para escribir corta el dictado: el teclado manda.
                .onFocusChanged { if (it.isFocused) dictado.detener() }
                .semantics { contentDescription = L.t("Descripción del reporte", "Report description") }
        )
        FilaDictado(dictado, descripcion, limite, onCambio)
        if (sugerencias.isNotEmpty() && descripcion.isEmpty() && !dictado.escuchando) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sugerencias.forEach { frase ->
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(SurfaceContainerHigh)
                        .clickable { onCambio(frase); AppHaptics.impacto() }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(frase, style = BodyXsMedium, color = OnSurfaceVariant)
                    }
                }
            }
        }
    }
}
