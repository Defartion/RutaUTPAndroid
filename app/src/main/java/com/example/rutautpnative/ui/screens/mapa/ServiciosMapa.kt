package com.example.rutautpnative.ui.screens.mapa

import com.example.rutautpnative.ui.components.animarCamara
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.data.routing.TransitPlanner
import com.example.rutautpnative.data.tracking.MQTTTrackingProvider
import com.example.rutautpnative.data.tracking.TrackingProviderFactory
import com.example.rutautpnative.data.ubicacion.LocationService
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraPositionState

data class PosicionMapa(val punto: LatLng, val instanteMs: Long)

class ServiciosMapa(
    val buscar: suspend (String) -> PlacesService.Resultado = { PlacesService.buscarTexto(it) },
    val sugerir: suspend (String) -> PlacesService.ResultadoSugerencias = { PlacesService.buscarSugerencias(it) },
    val rutas: suspend () -> List<RutaGTFS> = { GTFSRepository.rutas() },
    val cercanas: suspend (LatLng, Double) -> List<RutaGTFS> = { punto, radio -> GTFSRepository.rutasCercaDe(punto, radio) },
    val proveedor: () -> MQTTTrackingProvider? = { TrackingProviderFactory.crearReal() },
    val institucional: () -> Boolean = { TransporteApp.busesUTPActivos },
    val utpPendiente: () -> Boolean = { TransporteApp.rutasUTPPendientes },
    val caminar: TransitPlanner.CaminatasReales = TransitPlanner.CaminatasReales { a, b -> TransitPlanner.caminataReal(a, b) },
    val reloj: () -> Long = { android.os.SystemClock.elapsedRealtime() },
    val falloCatalogo: () -> Boolean = { GTFSRepository.errorCarga.value != null },
    val reintentarCatalogo: suspend () -> Unit = { GTFSRepository.rutas(reintentar = true); Unit },
    val localizar: suspend (Long) -> PosicionMapa? = { antiguedad ->
        LocationService.lecturaParaMapa(antiguedad)?.let {
            PosicionMapa(LatLng(it.latitude, it.longitude), it.elapsedRealtimeNanos / 1_000_000L)
        }
    }
)

interface ControlCamaraMapa {
    suspend fun centrar(punto: LatLng, zoom: Float)
    suspend fun encuadrar(puntos: List<LatLng>)
    suspend fun encuadrarSinAnimacion(puntos: List<LatLng>) = encuadrar(puntos)
    /** Centra con una duración propia; por defecto, como `centrar`. */
    suspend fun acercar(punto: LatLng, zoom: Float, duracionMs: Int) = centrar(punto, zoom)
}

internal class CamaraGoogle(private val estado: CameraPositionState) : ControlCamaraMapa {
    override suspend fun centrar(punto: LatLng, zoom: Float) {
        if (!com.example.rutautpnative.data.google.ServiciosGoogle.mapaConfigurado) return
        val actual = estado.position
        if (!estado.isMoving && actual.target == punto && actual.zoom == zoom &&
            actual.bearing == 0f && actual.tilt == 0f) return
        estado.animarCamara(CameraUpdateFactory.newLatLngZoom(punto, zoom))
    }
    override suspend fun acercar(punto: LatLng, zoom: Float, duracionMs: Int) {
        if (!com.example.rutautpnative.data.google.ServiciosGoogle.mapaConfigurado) return
        estado.animarCamara(CameraUpdateFactory.newLatLngZoom(punto, zoom), duracionMs)
    }
    override suspend fun encuadrar(puntos: List<LatLng>) = mostrar(puntos, true)
    override suspend fun encuadrarSinAnimacion(puntos: List<LatLng>) = mostrar(puntos, false)

    private suspend fun mostrar(puntos: List<LatLng>, animar: Boolean) {
        if (puntos.isEmpty() || !com.example.rutautpnative.data.google.ServiciosGoogle.mapaConfigurado) return
        val bounds = LatLngBounds.builder()
        puntos.forEach(bounds::include)
        val ajuste = CameraUpdateFactory.newLatLngBounds(bounds.build(), 48)
        if (animar) estado.animarCamara(ajuste, 780) else estado.move(ajuste)
    }
}
