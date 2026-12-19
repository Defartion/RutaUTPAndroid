package com.example.rutautpnative.ui.screens.mapa

import com.example.rutautpnative.ui.components.TemaMapa
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.geo.Geocodificacion
import com.example.rutautpnative.data.ubicacion.LocationService
import com.example.rutautpnative.data.ubicacion.UbicacionEnVivo
import com.example.rutautpnative.data.ubicacion.UbicacionPuntual
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

//----Compartir mi ubicación durante el viaje (CompartirUbicacionView de iOS e9de001)----
// En vivo, con un enlace que vence con el viaje o el tiempo elegido, o un punto
// fijo de Google Maps. Sin servicio configurado solo queda el punto fijo.

/** Círculo sobre las llamadas de emergencia; relleno mientras se comparte. */
@Composable
internal fun BotonCompartirUbicacion() {
    var abierto by remember { mutableStateOf(false) }
    val activa = UbicacionEnVivo.sesion != null
    Box(
        Modifier.size(48.dp).shadow(4.dp, CircleShape).clip(CircleShape)
            .background(if (activa) AcentoInterfaz else AppSurface)
            .clickable(role = Role.Button) { AppHaptics.impacto(); abierto = true }
            .semantics {
                contentDescription = if (activa) L.t("Gestionar ubicación en vivo", "Manage live location")
                else L.t("Compartir mi ubicación", "Share my location")
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(if (activa) Icons.Filled.ShareLocation else Icons.Filled.IosShare, null,
            tint = if (activa) androidx.compose.ui.graphics.Color.White else AcentoInterfaz, modifier = Modifier.size(22.dp))
    }
    if (abierto) CompartirUbicacionSheet { abierto = false }
}

private enum class ModoEnvio { EN_VIVO, PUNTUAL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompartirUbicacionSheet(onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelo = UbicacionEnVivo
    var minutos by remember { mutableIntStateOf(15) }
    var punto by remember { mutableStateOf<Location?>(null) }
    var calle by remember { mutableStateOf<String?>(null) }
    var buscando by remember { mutableStateOf(true) }
    var preparando by remember { mutableStateOf<ModoEnvio?>(null) }
    var reintento by remember { mutableIntStateOf(0) }
    var accion by remember { mutableStateOf<Job?>(null) }
    var copiado by remember { mutableStateOf(false) }
    val autorizado = LocationService.estaAutorizado
    val puntoVisible = modelo.puntoEnviado ?: punto
    val envioDeshabilitado = buscando || preparando != null || modelo.iniciando || !autorizado

    suspend fun localizar() {
        buscando = true
        punto = UbicacionPuntual.lectura(contexto, precisionM = 5000f)
        buscando = false
    }
    LaunchedEffect(reintento) { localizar() }
    LaunchedEffect(punto?.time) {
        calle = null
        val actual = punto ?: return@LaunchedEffect
        calle = Geocodificacion.direccionDe(LatLng(actual.latitude, actual.longitude), contexto)
    }
    DisposableEffect(Unit) { onDispose { accion?.cancel() } }

    fun preparar(modo: ModoEnvio) {
        if (envioDeshabilitado) return
        preparando = modo
        modelo.aviso = null
        accion = scope.launch {
            try {
                when (modo) {
                    ModoEnvio.EN_VIVO -> modelo.iniciar(contexto, minutos, punto)?.let { enlace ->
                        copiado = false
                        compartir(contexto, enlace, vivo = true)
                    }
                    ModoEnvio.PUNTUAL -> {
                        if (punto?.let { UbicacionPuntual.vigente(it, 45_000, 5000f) } != true) { calle = null; localizar() }
                        val actual = punto ?: return@launch
                        if (!LocationService.estaAutorizado) return@launch
                        val enlace = Uri.Builder().scheme("https").authority("www.google.com").path("maps/search/")
                            .appendQueryParameter("api", "1")
                            .appendQueryParameter("query", "${actual.latitude},${actual.longitude}").build().toString()
                        compartir(contexto, enlace, vivo = false, lugar = calle)
                    }
                }
            } finally {
                preparando = null
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Compartir mi ubicación", "Share my location"), style = HeadlineSm, color = OnSurface,
                    modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = onCerrar) { Text(L.t("Listo", "Done")) }
            }

            // Tarjeta con el mapa y la lectura.
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada)) {
                puntoVisible?.let { p ->
                    val coordenada = LatLng(p.latitude, p.longitude)
                    if (com.example.rutautpnative.data.google.ServiciosGoogle.mapaConfigurado) key(coordenada) {
                        val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(coordenada, 15.5f) }
                        GoogleMap(modifier = Modifier.fillMaxWidth().height(175.dp).clearAndSetSemantics { }, cameraPositionState = camara,
                            googleMapOptionsFactory = { GoogleMapOptions().liteMode(true) },
                            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false)) {
                            TemaMapa()
                            Marker(state = rememberMarkerState(position = coordenada))
                        }
                    }
                }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.MyLocation, null, tint = AcentoInterfaz, modifier = Modifier.size(14.dp))
                        Text(L.t("Mi ubicación", "My location"), style = BodyXsMedium, color = AcentoInterfaz)
                    }
                    when {
                        puntoVisible != null -> {
                            Text(if (modelo.sesion != null) L.t("Ubicación en vivo", "Live location") else calle ?: L.t("Ubicación actual", "Current location"),
                                style = HeadlineXs, color = OnSurface)
                            if (puntoVisible.accuracy > 100) Text(L.t("Ubicación aproximada", "Approximate location"), style = BodyXs, color = OnSurface)
                            Text(L.f("Lectura de las {0}", "Location at {0}", hora(puntoVisible.time)), style = BodyXs, color = OnSurfaceVariant)
                        }
                        buscando -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(L.t("Buscando tu ubicación…", "Finding your location…"), style = BodyMd)
                        }
                        else -> {
                            Text(if (!autorizado) L.t("Permite el acceso a tu ubicación en Ajustes.", "Allow location access in Settings.")
                                else L.t("Aún no hay una ubicación reciente.", "A recent location is not available yet."), style = BodyMd)
                            if (!autorizado) TextButton(onClick = {
                                runCatching { contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + contexto.packageName))) }
                            }) { Text(L.t("Abrir Ajustes", "Open Settings")) }
                            else TextButton(onClick = { reintento++ }) { Text(L.t("Reintentar ubicación", "Retry location")) }
                        }
                    }
                }
            }

            val actual = modelo.sesion
            val enlace = modelo.enlace
            if (actual != null && enlace != null) {
                // Sesión activa.
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.ShareLocation, null, tint = AcentoInterfaz)
                        Text(L.f("Compartiendo hasta las {0}", "Sharing until {0}", hora(actual.finMs)), style = HeadlineXs, color = OnSurface)
                    }
                    if (modelo.sinConexion) Text(L.t("Conexión interrumpida. Reintentando…", "Connection interrupted. Retrying…"), style = BodyXs, color = OnSurfaceVariant)
                    Button(onClick = { compartir(contexto, enlace, vivo = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(L.t("Compartir enlace", "Share link"))
                    }
                    OutlinedButton(onClick = {
                        (contexto.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                            ?.setPrimaryClip(ClipData.newPlainText(L.t("Ubicación en vivo", "Live location"), enlace))
                        copiado = true
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(if (copiado) Icons.Filled.Check else Icons.Filled.Link, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(if (copiado) L.t("Enlace copiado", "Link copied") else L.t("Copiar enlace", "Copy link"))
                    }
                    TextButton(onClick = { modelo.detener(); copiado = false }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(L.t("Dejar de compartir", "Stop sharing"), color = AppError)
                    }
                }
            } else {
                if (modelo.origen != null) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L.t("Ubicación en vivo", "Live location"), style = HeadlineXs, color = OnSurface)
                    Text(L.t("Quien tenga el enlace podrá seguirte incluso con la pantalla bloqueada. Se cierra al terminar el viaje o el tiempo elegido.",
                        "Anyone with the link can follow you even when your screen is locked. Sharing ends when the trip or the selected time ends."),
                        style = BodySm, color = OnSurfaceVariant)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        listOf(15 to L.t("15 minutos", "15 minutes"), 60 to L.t("1 hora", "1 hour")).forEachIndexed { i, (valor, texto) ->
                            SegmentedButton(selected = minutos == valor, onClick = { minutos = valor }, enabled = !envioDeshabilitado,
                                shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(texto) }
                        }
                    }
                    if (preparando == ModoEnvio.EN_VIVO) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(L.t("Preparando enlace…", "Preparing link…"), style = HeadlineXs,
                                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                            TextButton(onClick = { accion?.cancel(); modelo.detener() }) { Text(L.t("Cancelar", "Cancel")) }
                        }
                        Text(L.t("Si el servicio estaba en reposo, puede tardar alrededor de un minuto.",
                            "If the service was asleep, this can take about a minute."), style = BodyXs, color = OnSurfaceVariant)
                    } else Button(onClick = { preparar(ModoEnvio.EN_VIVO) }, enabled = !envioDeshabilitado, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.ShareLocation, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(L.t("Compartir en vivo", "Share live location"))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { preparar(ModoEnvio.PUNTUAL) }, enabled = !envioDeshabilitado, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.IosShare, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(L.t("Enviar ubicación actual", "Send current location"))
                    }
                    Text(if (modelo.origen == null) L.t("Envía un punto de Google Maps. El seguimiento en vivo aún no está disponible.",
                        "Send a pin in Google Maps. Live sharing isn’t available yet.")
                        else L.t("Envía un punto fijo de Google Maps.", "Send a fixed pin in Google Maps."), style = BodyXs, color = OnSurfaceVariant)
                    if (preparando == ModoEnvio.PUNTUAL) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            modelo.aviso?.let { aviso ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.ErrorOutline, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(aviso, style = BodyXs, color = OnSurfaceVariant)
                }
            }
        }
    }
}

private fun hora(ms: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.forLanguageTag(L.codigo)).format(Date(ms))

/** Hoja para compartir de Android con el enlace y su título. */
private fun compartir(contexto: Context, enlace: String, vivo: Boolean, lugar: String? = null) {
    val titulo = if (vivo) L.t("Te comparto mi ubicación en vivo", "Follow my live location") else lugar ?: L.t("Mi ubicación", "My location")
    val enviar = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, titulo)
        .putExtra(Intent.EXTRA_TEXT, if (vivo) "$titulo\n$enlace" else enlace)
    runCatching { contexto.startActivity(Intent.createChooser(enviar, titulo)) }
}
