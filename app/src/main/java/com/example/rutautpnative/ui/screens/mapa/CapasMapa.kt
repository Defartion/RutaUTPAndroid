package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.R
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.routing.RecorridoVigente
import com.example.rutautpnative.data.tracking.MapVehiclePreferences
import com.example.rutautpnative.data.tracking.RouteChangesService.AlertaCambio
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.agruparAvisos
import com.example.rutautpnative.ui.screens.MAXIMO_AVISOS_SIN_RUTA
import com.example.rutautpnative.ui.screens.colorMotivo
import com.example.rutautpnative.ui.screens.etiquetaMotivo
import com.example.rutautpnative.ui.screens.iconoMotivo
import com.example.rutautpnative.ui.theme.OnSurface
import com.example.rutautpnative.ui.theme.Secondary
import com.example.rutautpnative.ui.theme.SurfaceContainerLowest
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// El SDK mueve el punto con los mosaicos. No hay que pedir la proyección
// a Google Maps desde el hilo principal en cada fotograma del desplazamiento.
@Composable
@GoogleMapComposable
internal fun PuntoUbicacion(vm: MapaViewModel) {
    val punto = vm.userRealCoordinate ?: return
    val estado = remember { MarkerState(punto) }.apply { position = punto }
    MarkerComposable(keys = arrayOf<Any>(Secondary), state = estado, anchor = Offset(.5f, .5f),
        title = L.t("Mi ubicación", "My location"), zIndex = 12f, onClick = { true }) {
        PulsingUserMarker(animado = false)
    }
}

// El halo decorativo solo necesita una proyección al terminar de mover
// la cámara. El marcador nativo permanece visible también durante el gesto.
@Composable
internal fun HaloUbicacion(vm: MapaViewModel, modifier: Modifier) {
    val camara = vm.cameraPositionState
    if (camara.isMoving) return
    val posicion = vm.userRealCoordinate ?: return
    val punto = remember(camara.position, posicion, camara.isMoving) { camara.projection?.toScreenLocation(posicion) } ?: return
    val escala = escalaPulso()
    Box(modifier) {
        Box(Modifier.offset { IntOffset(punto.x - 16.dp.roundToPx(), punto.y - 16.dp.roundToPx()) }
            .size(32.dp).graphicsLayer {
                scaleX = escala.value
                scaleY = escala.value
                alpha = (1.6f - escala.value) * .5f
            }.border(1.5.dp, Secondary, CircleShape))
    }
}

@Composable
@GoogleMapComposable
internal fun FlotaEnMapa(vm: MapaViewModel) {
    val recursos = LocalContext.current.resources
    // Los 36 rumbos comparten una única tira decodificada, incluso cuando
    // MarkerComposable vuelve a crear el bitmap de un micro que está girando.
    val fotogramas by produceState<ImageBitmap?>(null, recursos) {
        value = withContext(Dispatchers.IO) { ImageBitmap.imageResource(recursos, R.drawable.bus_giros) }
    }
    val tira = fotogramas ?: return
    // Durante un gesto Maps transforma los marcadores ya dibujados. El
    // proveedor sigue recibiendo posiciones y se aplica la última al parar.
    val flota by produceState(remember(vm) { vm.busesAnimados }, vm.cameraPositionState) {
        snapshotFlow { if (vm.cameraPositionState.isMoving) null else vm.busesAnimados }
            .collect { if (it != null) value = it }
    }
    val seleccion = vm.busSeleccionado?.id
    val visibles = MapVehiclePreferences.visibles(flota, seleccion) { it.id }
    val cantidad = marcadoresListos(visibles.size, vm, lote = 2)
    visibles.take(cantidad).forEach { bus ->
        key(bus.id) {
            val punto = LatLng(bus.lat, bus.lon)
            val estado = remember { MarkerState(punto) }.apply { position = punto }
            val seleccionado = seleccion == bus.id
            MarkerComposable(
                keys = arrayOf<Any>(bus.linea, bus.color, indiceFotogramaBus(bus.heading),
                    seleccionado, OnSurface, SurfaceContainerLowest),
                state = estado, anchor = BusMarkerAncla, title = L.t("Línea", "Route") + " ${bus.linea}",
                onClick = {
                    vm.busesAnimados.firstOrNull { it.id == bus.id }?.let(vm::seleccionarBus)
                    true
                }
            ) {
                BusMarker3D(bus.linea, bus.color, bus.heading, seleccionado, tira)
            }
        }
    }
}

// Cada MarkerComposable crea y mide una vista para obtener su icono. Repartir
// el primer montaje entre fotogramas sin retirar los que ya están visibles.
@Composable
private fun marcadoresListos(total: Int, vm: MapaViewModel, lote: Int): Int {
    var listos by remember(vm) { mutableIntStateOf(lote) }
    LaunchedEffect(vm, total) {
        while (listos < total) {
            if (vm.cameraPositionState.isMoving) {
                snapshotFlow { vm.cameraPositionState.isMoving }.first { !it }
            }
            withFrameNanos { }
            if (!vm.cameraPositionState.isMoving) listos += lote
        }
    }
    return minOf(total, listos)
}

private data class TrazoAviso(val puntos: List<LatLng>, val cerrado: Boolean)
private data class GrupoMapa(val aviso: AlertaCambio, val ids: Set<String>, val trazos: List<TrazoAviso>)

private fun prepararAvisos(grupos: List<List<AlertaCambio>>, catalogo: Map<String, RutaGTFS>): List<GrupoMapa> {
    val vistos = HashSet<Pair<String, TrazoAviso>>()
    return grupos.mapNotNull { grupo ->
        val primero = grupo.first()
        val motivo = primero.motivo ?: return@mapNotNull null
        val trazos = buildList {
            fun agregar(puntos: List<LatLng>, cerrado: Boolean) {
                if (puntos.size < 2) return
                val trazo = TrazoAviso(puntos, cerrado)
                if (vistos.add(motivo.name to trazo)) add(trazo)
            }
            grupo.forEach { aviso ->
                catalogo[aviso.routeId]?.let { agregar(RecorridoVigente.tramo(aviso, it), true) }
                agregar(aviso.calleNueva, false)
            }
        }
        GrupoMapa(primero, grupo.mapTo(linkedSetOf()) { it.id }, trazos)
    }
}

@Composable
@GoogleMapComposable
internal fun AvisosEnMapa(vm: MapaViewModel, avisos: List<AlertaCambio>, sinGuia: Boolean,
                          catalogo: Map<String, RutaGTFS>, abrir: (Set<String>) -> Unit) {
    if (avisos.isEmpty()) return
    val preparados by produceState(emptyList<GrupoMapa>(), avisos, sinGuia, catalogo) {
        value = withContext(Dispatchers.Default) {
            val visibles = if (sinGuia) avisos.take(MAXIMO_AVISOS_SIN_RUTA) else avisos
            prepararAvisos(agruparAvisos(visibles), catalogo)
        }
    }
    // No reconstruir los iconos mientras los dedos cruzan el umbral de zoom.
    val camara = vm.cameraPositionState
    val alejado by produceState(remember(camara) { camara.position.zoom < 13.5f }, camara) {
        snapshotFlow { if (camara.isMoving) null else camara.position.zoom < 13.5f }
            .collect { if (it != null) value = it }
    }
    val patron = remember { listOf(Dash(14f), Gap(9f)) }
    val cantidad = marcadoresListos(preparados.size, vm, lote = 4)
    preparados.take(cantidad).forEach { (aviso, ids, trazos) ->
        val motivo = aviso.motivo ?: return@forEach
        val seleccionado = ids.any { it in vm.avisosDestacados }
        val compacto = alejado && !seleccionado
        key(aviso.id) {
            trazos.forEach { tramo ->
                Polyline(points = tramo.puntos, color = if (tramo.cerrado) colorMotivo(motivo) else Color(0xFF075DB5),
                    width = if (seleccionado) 12f else 7f, pattern = if (tramo.cerrado) patron else null,
                    clickable = true, onClick = { abrir(ids) }, zIndex = if (tramo.cerrado) 6f else 7f)
            }
            MarkerComposable(keys = arrayOf<Any>(motivo, seleccionado, compacto),
                state = MarkerState(aviso.coordenada), title = etiquetaMotivo(motivo),
                snippet = aviso.place, zIndex = 10f, onClick = { abrir(ids); true }) {
                Box(Modifier.size(if (compacto) 12.dp else if (seleccionado) 42.dp else 34.dp)
                    .clip(CircleShape).background(colorMotivo(motivo)), contentAlignment = Alignment.Center) {
                    if (!compacto) Icon(iconoMotivo(motivo), etiquetaMotivo(motivo),
                        tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
