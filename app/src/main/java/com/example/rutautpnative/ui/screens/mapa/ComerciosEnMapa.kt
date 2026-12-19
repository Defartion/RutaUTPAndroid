package com.example.rutautpnative.ui.screens.mapa

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.rutautpnative.data.negocios.*
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.model.Negocio
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.BurbujaLocal
import com.example.rutautpnative.ui.screens.NegocioBubbleMarker
import com.example.rutautpnative.ui.screens.tipoLocal
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.sin

@Composable
@GoogleMapComposable
internal fun ComerciosEnMapa(
    camara: CameraPositionState, recorrido: List<LatLng>, paradas: List<LatLng>, consultarGoogle: Boolean,
    ofertaAbierta: String?, localAbierto: String?, reducir: Boolean,
    abrirOferta: (Negocio) -> Unit, abrirLocal: (LocalRuta) -> Unit
) {
    val ciclo by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val activo = ciclo == Lifecycle.State.RESUMED
    val ofertas by produceState(emptyList<EnRuta<Negocio>>(), recorrido, activo) {
        if (!activo) return@produceState
        while (isActive) {
            value = NegociosService.promociones(recorrido)
            val ahora = java.time.ZonedDateTime.now()
            val manana = ahora.toLocalDate().plusDays(1).atStartOfDay(ahora.zone)
            delay(java.time.Duration.between(ahora, manana).toMillis().coerceAtLeast(1000))
        }
    }
    val locales by produceState(emptyList<EnRuta<LocalRuta>>(), recorrido) {
        value = NegociosService.locales(recorrido)
    }
    val google by produceState(emptyList<EnRuta<LocalRuta>>(), recorrido, consultarGoogle) {
        if (consultarGoogle) PlacesService.localesEnRuta(recorrido) { value = it }
    }

    // Solo leer la proyección cuando el mapa se detiene. Mientras se desplaza
    // Google Maps conserva y transforma los marcadores que ya están dibujados.
    var area by remember { mutableStateOf<LatLngBounds?>(null) }
    val configuracion = androidx.compose.ui.platform.LocalConfiguration.current
    LaunchedEffect(camara, configuracion) {
        snapshotFlow { if (camara.isMoving) null else camara.position }.collect { posicion ->
            if (posicion != null) area = camara.projection?.visibleRegion?.latLngBounds
        }
    }
    val zona = area ?: return
    val visibles = remember(zona, ofertas, locales, google, paradas, ofertaAbierta, localAbierto) {
        comerciosVisibles(zona, ofertas, google + locales, paradas, ofertaAbierta, localAbierto)
    }
    val accesibilidad = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val animar = activo && !reducir && accesibilidad?.isTouchExplorationEnabled != true &&
        !camara.isMoving && ofertaAbierta == null && localAbierto == null
    visibles.ofertas.forEach { oferta ->
        key(oferta.id) {
            PinOferta(oferta, oferta.id == ofertaAbierta, animar, abrirOferta)
        }
    }
    visibles.locales.forEach { local ->
        key(local.id) {
            val lugar = local.lugar
            val seleccionado = localAbierto == local.id
            val estado = remember { MarkerState(LatLng(lugar.lat, lugar.lon)) }
            MarkerComposable(keys = arrayOf<Any>(local.categoria, local.actividad, seleccionado),
                state = estado, title = lugar.nombre, snippet = tipoLocal(local), zIndex = -2f,
                onClick = { abrirLocal(local); true }) {
                BurbujaLocal(local, seleccionado)
            }
        }
    }
}

@Composable
@GoogleMapComposable
private fun PinOferta(oferta: Negocio, seleccionado: Boolean, animar: Boolean, abrir: (Negocio) -> Unit) {
    val estado = remember { MarkerState(LatLng(oferta.latitud, oferta.longitud)) }
    // La rotación nativa usa la punta del marcador como pivote. No volver a
    // generar el bitmap por fotograma, ni desplazar el local de su coordenada.
    var giro by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animar, oferta.id) {
        if (!animar) {
            giro = 0f
            return@LaunchedEffect
        }
        val fase = (oferta.id.hashCode() % 360) * PI / 180
        while (isActive) {
            withFrameMillis { ms -> giro = (6 * sin(ms % 2200L * 2 * PI / 2200 + fase)).toFloat() }
        }
    }
    MarkerComposable(keys = arrayOf<Any>(oferta.id, seleccionado), state = estado,
        title = oferta.nombre, snippet = L.t("Cupón demo", "Demo coupon") + " · " + oferta.cupon?.detalle?.texto().orEmpty(),
        rotation = giro, zIndex = -1f, onClick = { abrir(oferta); true }) {
        NegocioBubbleMarker(oferta, seleccionado)
    }
}
