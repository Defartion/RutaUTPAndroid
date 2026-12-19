package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.animarCamara
import com.example.rutautpnative.ui.components.TemaMapa
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.google.ServiciosGoogle
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.data.places.PlacesService.CategoriaAyuda
import com.example.rutautpnative.data.ubicacion.LocationService
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.navigation.DestinoPendiente
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.reducirMovimiento
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

//----Ayuda cercana por categoría (SeguridadZonas.swift de iOS, 206cc2d)----
// Comisarías, salud y bomberos alrededor del usuario o, sin ubicación, de la
// referencia de la app. El directorio local funciona también sin Google Places.

internal val CategoriaAyuda.titulo: String
    get() = when (this) {
        CategoriaAyuda.COMISARIAS -> L.t("Comisarías", "Police stations")
        CategoriaAyuda.SALUD -> L.t("Salud", "Healthcare")
        CategoriaAyuda.BOMBEROS -> L.t("Bomberos", "Fire stations")
    }

internal val CategoriaAyuda.icono: ImageVector
    get() = when (this) {
        CategoriaAyuda.COMISARIAS -> Icons.Filled.LocalPolice
        CategoriaAyuda.SALUD -> Icons.Filled.MedicalServices
        CategoriaAyuda.BOMBEROS -> Icons.Filled.LocalFireDepartment
    }

/// Pista de TalkBack del acceso.
internal val CategoriaAyuda.pista: String
    get() = when (this) {
        CategoriaAyuda.COMISARIAS -> L.t("Muestra las comisarías más cercanas en un mapa", "Shows the nearest police stations on a map")
        CategoriaAyuda.SALUD -> L.t("Muestra hospitales y centros de salud cercanos en un mapa", "Shows nearby hospitals and health centers on a map")
        CategoriaAyuda.BOMBEROS -> L.t("Muestra las compañías de bomberos más cercanas en un mapa", "Shows the nearest fire stations on a map")
    }

/// «Cerca de ti» en Seguridad > Ayuda: icono y nombre por categoría, sin
/// tarjeta, como en iOS. Con letra grande se apilan en columna.
@Composable
internal fun AyudaCercanaCategorias(router: AppRouter) {
    var abierta by remember { mutableStateOf<CategoriaAyuda?>(null) }
    val letraGrande = LocalConfiguration.current.fontScale >= 1.5f
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(L.t("Cerca de ti", "Near you"), style = HeadlineSm, color = OnSurface, modifier = Modifier.semantics { heading() })
        val acceso: @Composable (CategoriaAyuda, Modifier) -> Unit = { categoria, modifier ->
            Column(
                modifier
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = categoria.pista) { AppHaptics.seleccion(); abierta = categoria }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = if (letraGrande) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(categoria.icono, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                Text(categoria.titulo, style = BodySm, color = OnSurfaceVariant, textAlign = if (letraGrande) TextAlign.Start else TextAlign.Center)
            }
        }
        if (letraGrande) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CategoriaAyuda.entries.forEach { acceso(it, Modifier.fillMaxWidth()) }
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            CategoriaAyuda.entries.forEach { acceso(it, Modifier.weight(1f)) }
        }
    }
    abierta?.let { AyudaCercanaSheet(it, router) { abierta = null } }
}

/// Búsqueda real: lista y mapa. «Ir a esta zona» la abre en el Mapa.
@Composable
private fun AyudaCercanaSheet(categoria: CategoriaAyuda, router: AppRouter, onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducir = reducirMovimiento()
    var revision by remember { mutableIntStateOf(0) }
    var buscando by remember { mutableStateOf(true) }
    val mapaConfigurado = remember { ServiciosGoogle.mapaConfigurado }
    var tamanoMapa by remember { mutableStateOf(IntSize.Zero) }
    val lista = rememberLazyListState()
    var directorioLocal by remember { mutableStateOf(false) }
    var falloExterno by remember { mutableStateOf(false) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        LocationService.refrescarEstadoAutorizacion()
        if (LocationService.estaAutorizado) revision++
    }
    var resultados by remember { mutableStateOf<List<PlacesService.LugarAyuda>>(emptyList()) }
    var seleccionado by remember { mutableStateOf<Int?>(null) }
    var usaUbicacion by remember { mutableStateOf(false) }
    var centro by remember { mutableStateOf(TransporteApp.referenciaInicio) }
    val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(TransporteApp.referenciaInicio, 12.5f) }

    fun centrar(l: PlacesService.LugarAyuda) {
        if (!mapaConfigurado) return
        scope.launch {
            val destino = CameraUpdateFactory.newLatLngZoom(LatLng(l.lat, l.lon), 16f)
            if (reducir) camara.move(destino) else runCatching { camara.animarCamara(destino, 300) }
        }
    }

    LaunchedEffect(revision) {
        buscando = true
        falloExterno = false
        seleccionado = null
        resultados = emptyList()
        directorioLocal = false
        LocationService.refrescarEstadoAutorizacion()
        // Usa el último punto reciente o espera una lectura breve sin mantener activo el GPS.
        val ubicacion = if (LocationService.estaAutorizado) withTimeoutOrNull(3_500L) {
            val punto = LocationService.currentLocation().first {
                SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos in 0L..60_000_000_000L
            }
            LatLng(punto.latitude, punto.longitude)
        } else null
        usaUbicacion = ubicacion != null
        centro = ubicacion ?: TransporteApp.referenciaInicio
        val respuesta = PlacesService.ayudaCercana(categoria, centro)
        resultados = respuesta.lugares
        directorioLocal = respuesta.directorioLocal
        buscando = false
        lista.scrollToItem(0)
    }

    val referencia = when {
        usaUbicacion -> L.t("Cerca de tu ubicación", "Near your location")
        TransporteApp.utpComoReferencia -> L.t("Desde el campus UTP", "From the UTP campus")
        TransporteApp.sedeVisible == null -> L.t("Desde el centro", "From downtown")
        else -> L.t("Desde tu sede", "From your workplace")
    }
    fun distancia(l: PlacesService.LugarAyuda): String {
        val km = java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag(L.codigo)).apply {
            minimumFractionDigits = 1; maximumFractionDigits = 1
        }.format(GTFSRepository.distanciaMetros(centro, LatLng(l.lat, l.lon)) / 1000)
        return if (usaUbicacion) L.f("{0} km de ti · en línea recta", "{0} km from you · straight line", km)
        else L.f("{0} km de la referencia · en línea recta", "{0} km from the reference · straight line", km)
    }

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(categoria.titulo, style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(referencia, style = BodySm, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
                if (!buscando && !usaUbicacion) {
                    TextButton(onClick = {
                        if (LocationService.estaAutorizado) revision++
                        else permiso.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    }) { Text(L.t("Usar mi ubicación actual", "Use my current location")) }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (mapaConfigurado) BoxWithConstraints(Modifier.padding(horizontal = 20.dp)) {
                GoogleMap(
                    modifier = Modifier.fillMaxWidth().height((maxHeight * 0.36f).coerceIn(120.dp, 230.dp)).onSizeChanged { tamanoMapa = it }.clip(RoundedCornerShape(18.dp)),
                    cameraPositionState = camara,
                    properties = MapProperties(isMyLocationEnabled = usaUbicacion && LocationService.estaAutorizado),
                    uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false, myLocationButtonEnabled = false)
                ) {
                    TemaMapa()
                    // El directorio puede responder antes de que Google Maps termine de inicializarse.
                    LaunchedEffect(buscando, centro, resultados, tamanoMapa) {
                        if (buscando || seleccionado != null || tamanoMapa == IntSize.Zero) return@LaunchedEffect
                        val limites = LatLngBounds.builder().include(centro)
                        resultados.take(5).forEach { limites.include(LatLng(it.lat, it.lon)) }
                        val region = limites.build()
                        val margen = minOf(tamanoMapa.width, tamanoMapa.height) / 6
                        val destino = if (region.northeast == region.southwest) CameraUpdateFactory.newLatLngZoom(centro, 13f)
                            else CameraUpdateFactory.newLatLngBounds(region, tamanoMapa.width, tamanoMapa.height, margen)
                        camara.move(destino)
                    }
                    resultados.forEachIndexed { i, l ->
                        key(l) {
                            val activo = seleccionado == i
                            Marker(
                                state = remember { MarkerState(position = LatLng(l.lat, l.lon)) },
                                title = l.nombre,
                                icon = remember(activo) {
                                    BitmapDescriptorFactory.defaultMarker(if (activo) BitmapDescriptorFactory.HUE_AZURE else BitmapDescriptorFactory.HUE_RED)
                                },
                                zIndex = if (activo) 2f else 1f,
                                onClick = {
                                    seleccionado = i
                                    centrar(l)
                                    scope.launch { lista.scrollToItem(i + 1) }
                                    true
                                }
                            )
                        }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), state = lista, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    buscando -> item {
                        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(L.t("Buscando lugares…", "Finding places…"), style = BodySm, color = OnSurfaceVariant)
                        }
                    }
                    resultados.isEmpty() -> item {
                        Text(L.t("No encontramos lugares de esta categoría cerca de la referencia.",
                            "No places in this category were found near the reference location."), style = BodySm, color = OnSurfaceVariant)
                        TextButton(onClick = {
                            val url = Uri.parse("https://www.google.com/maps/search/").buildUpon()
                                .appendQueryParameter("api", "1").appendQueryParameter("query", categoria.titulo).build()
                            falloExterno = runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, url)) }.isFailure
                        }) { Text(L.t("Ver en Google Maps", "View in Google Maps")) }
                        if (falloExterno) Text(L.t("No pudimos buscar el lugar. Revisa tu conexión.", "Could not find the location. Check your connection."))
                        OutlinedButton(onClick = { revision++ }, modifier = Modifier.padding(top = 8.dp)) { Text(L.t("Reintentar", "Retry")) }
                    }
                    else -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (directorioLocal) Text(
                                    L.t("Directorio de Trujillo · Ubicaciones referenciales", "Trujillo directory · Approximate locations"),
                                    style = BodyXs, color = OnSurfaceVariant
                                )
                                if (mapaConfigurado) Text(L.t("Toca un lugar para verlo en el mapa", "Tap a place to view it on the map"), style = BodyXs, color = OnSurfaceVariant)
                            }
                        }
                        itemsIndexed(resultados) { i, l ->
                            val elegida = seleccionado == i
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (elegida) PrimaryContainer.copy(alpha = 0.45f) else SurfaceContainerLowest)
                                    .border(1.5.dp, if (elegida) AcentoInterfaz else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(16.dp))
                                    .clickable(onClickLabel = L.t("Ver ubicación en el mapa", "View location on map")) {
                                        AppHaptics.seleccion(); seleccionado = i; centrar(l)
                                    }
                                    .semantics { selected = elegida }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(PrimaryContainer), contentAlignment = Alignment.Center) {
                                        Icon(categoria.icono, null, tint = OnPrimaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(l.nombre, style = BodyMdMedium, color = OnSurface)
                                        Text(distancia(l), style = BodyXs, color = OnSurfaceVariant)
                                        // Misma regla que la guía del mapa: a un paso, mejor a pie.
                                        // Solo desde la ubicación real, no desde la referencia.
                                        if (usaUbicacion && com.example.rutautpnative.data.routing.CaminataDirecta.convieneCaminar(centro, LatLng(l.lat, l.lon))) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, tint = AcentoInterfaz, modifier = Modifier.size(14.dp))
                                                Text(L.t("Puedes ir caminando", "You can walk there"), style = BodyXsMedium, color = AcentoInterfaz)
                                            }
                                        }
                                    }
                                    Icon(if (elegida) Icons.Filled.CheckCircle else Icons.Filled.Map, null, tint = AcentoInterfaz)
                                }
                                DatoAyuda(l.direccion.ifBlank { L.t("Dirección no disponible", "Address unavailable") }, Icons.Filled.Place)
                                l.telefono?.let { DatoAyuda(it, Icons.Filled.Phone) }
                                l.web?.let { web -> DatoAyuda(runCatching { java.net.URI(web).host }.getOrNull() ?: web, Icons.Filled.Language) }
                            }
                        }
                    }
                }
            }
            seleccionado?.let { resultados.getOrNull(it) }?.let { l ->
                HorizontalDivider(color = OutlineVariant.copy(alpha = 0.45f))
                Column(Modifier.fillMaxWidth().background(AppSurface).padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(l.nombre, style = BodySmMedium, color = OnSurface, maxLines = 2)
                    Button(
                        onClick = {
                            router.destinoPendiente = DestinoPendiente(l.nombre, l.lat, l.lon)
                            onCerrar()
                            router.navigate(AppScreen.MapaPrincipal)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)
                    ) {
                        Icon(Icons.Filled.NearMe, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(L.t("Ir a esta zona", "Go to this area"), style = BodyMdMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DatoAyuda(texto: String, icono: ImageVector) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(texto, style = BodySm, color = OnSurfaceVariant)
    }
}
