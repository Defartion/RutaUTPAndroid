package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.animarCamara
import com.example.rutautpnative.ui.components.TemaMapa
import com.example.rutautpnative.ui.components.mapaDespuesDeControles
import com.example.rutautpnative.ui.components.ordenAccesiblePantalla

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.selected
import com.example.rutautpnative.ui.components.RutaOpcionCard
import com.example.rutautpnative.ui.components.AccionTarjetaRuta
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TripOrigin
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rutautpnative.data.geo.Geocodificacion
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.navigation.DestinoPendiente
import com.example.rutautpnative.ui.components.BottomNavBar
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.DivisorSeccion
import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import com.example.rutautpnative.ui.components.Signable
import com.example.rutautpnative.ui.components.iconoParaCategoria
import com.example.rutautpnative.ui.components.senableAccion
import com.example.rutautpnative.ui.components.signable
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Pantalla
/** Fila de lugar o paradero guardado, como la de iOS: icono en cuadro, nombre, dirección y «Frecuente». */
@Composable
internal fun LugarRow(lugar: LugarGuardado, esParadero: Boolean = false, onClick: () -> Unit) {
    val descripcion = lugar.nombre + ", " + lugar.direccion + (if (lugar.esFrecuente) L.t(". Frecuente", ". Frequent") else "")
    val pista = if (esParadero) L.t("Muestra las opciones del paradero guardado", "Shows saved stop options")
        else L.t("Muestra las opciones del lugar guardado", "Shows saved place options")
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = pista, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = descripcion }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val icono = if (esParadero && lugar.iconoPersonalizado == null) Icons.Filled.DirectionsBus else com.example.rutautpnative.ui.components.iconoParaLugar(lugar)
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainerLow), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = if (lugar.esFijo || esParadero) AcentoInterfaz else OnSurfaceVariant, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(lugar.nombre, style = BodyMdMedium, color = OnSurface)
            if (lugar.direccion.isNotEmpty()) Text(lugar.direccion, style = BodySm, color = OnSurfaceVariant, maxLines = 2)
            if (lugar.esFrecuente) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Star, null, tint = OnSurfaceVariant, modifier = Modifier.size(12.dp))
                Text(L.t("Frecuente", "Frequent"), style = BodyXs.copy(fontWeight = FontWeight.Medium), color = OnSurfaceVariant)
            }
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/// Mapa a pantalla completa de un lugar guardado (LugarDetailSheet de iOS
/// fc8563a): el lugar en el mapa, tipo de mapa, mi ubicación y una ficha con
/// «Cómo llegar», «Transporte cercano», editar y quitar.
@Composable
internal fun LugarDetailSheet(lugar: LugarGuardado, router: AppRouter, onEditar: () -> Unit, onEliminar: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducir = com.example.rutautpnative.ui.components.reducirMovimiento()
    var intento by remember { mutableIntStateOf(0) }
    var buscandoCoord by remember { mutableStateOf(true) }
    var coordenada by remember { mutableStateOf<LatLng?>(null) }
    var tipoMapa by remember { mutableStateOf(com.google.maps.android.compose.MapType.NORMAL) }
    var menuTipo by remember { mutableStateOf(false) }
    var fichaExpandida by remember { mutableStateOf(true) }
    var confirmarEliminar by remember { mutableStateOf(false) }
    var navegando by remember { mutableStateOf(false) }
    var buscandoUbicacion by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val permisoUbicacion = com.example.rutautpnative.data.ubicacion.LocationService.estaAutorizado
    val camara = com.google.maps.android.compose.rememberCameraPositionState()

    fun mover(destino: LatLng) {
        scope.launch {
            val update = com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(destino, 16.5f)
            if (reducir) camara.move(update) else runCatching { camara.animarCamara(update, 300) }
        }
    }

    // La coordenada guardada o, si aún no tiene, la geocodificación de su dirección.
    LaunchedEffect(intento) {
        buscandoCoord = true
        val lat = lugar.lat
        val lon = lugar.lon
        val punto = if (lat != null && lon != null && lat.isFinite() && lon.isFinite()) LatLng(lat, lon)
        else if (lugar.direccion.isNotBlank()) Geocodificacion.coordenadaDe("${lugar.direccion}, Trujillo, Perú", context)
        else null
        coordenada = punto
        punto?.let { camara.move(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(it, 16.5f)) }
        buscandoCoord = false
    }

    fun abrirDestino(transporte: Boolean) {
        val c = coordenada ?: return
        if (navegando) return
        navegando = true
        val destino = DestinoPendiente(lugar.nombre, c.latitude, c.longitude)
        if (transporte) router.lugarCercanoPendiente = destino else router.destinoPendiente = destino
        onDismiss()
        router.navigate(if (transporte) AppScreen.Rutas else AppScreen.MapaPrincipal)
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().ordenAccesiblePantalla().background(AppBackground)) {
            val c = coordenada
            if (c != null) {
                com.google.maps.android.compose.GoogleMap(
                    modifier = Modifier.fillMaxSize().mapaDespuesDeControles(),
                    cameraPositionState = camara,
                    properties = com.google.maps.android.compose.MapProperties(mapType = tipoMapa, isMyLocationEnabled = permisoUbicacion),
                    uiSettings = com.google.maps.android.compose.MapUiSettings(
                        zoomControlsEnabled = false, mapToolbarEnabled = false, myLocationButtonEnabled = false, compassEnabled = true
                    ),
                    contentPadding = PaddingValues(top = 64.dp, bottom = 220.dp)
                ) {
                    TemaMapa()
                    com.google.maps.android.compose.Marker(
                        state = com.google.maps.android.compose.rememberMarkerState(key = lugar.id, position = c),
                        title = lugar.nombre
                    )
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    if (buscandoCoord) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text(L.t("Localizando el lugar…", "Locating this place…"), style = BodySm, color = OnSurfaceVariant)
                    } else {
                        Icon(Icons.Filled.LocationOff, null, tint = OnSurfaceVariant, modifier = Modifier.size(32.dp))
                        Text(L.t("No pudimos localizar esta dirección.", "We could not locate this address."), style = BodySm, color = OnSurface)
                        TextButton(onClick = { intento++ }, modifier = Modifier.heightIn(min = 44.dp)) { Text(L.t("Reintentar", "Try again")) }
                    }
                }
            }

            //----Controles superiores: cerrar | tipo de mapa · mi ubicación · centrar----
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(shape = CircleShape, color = AppSurface.copy(alpha = 0.92f), shadowElevation = 2.dp) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, L.t("Cerrar", "Close"), tint = OnSurface) }
                }
                Spacer(Modifier.weight(1f))
                if (c != null) Surface(shape = RoundedCornerShape(50), color = AppSurface.copy(alpha = 0.92f), shadowElevation = 2.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            val nombreTipo = when (tipoMapa) {
                                com.google.maps.android.compose.MapType.SATELLITE -> L.t("Satelital", "Satellite")
                                com.google.maps.android.compose.MapType.HYBRID -> L.t("Híbrido", "Hybrid")
                                else -> L.t("Estándar", "Standard")
                            }
                            IconButton(onClick = { menuTipo = true }, modifier = Modifier.semantics { stateDescription = nombreTipo }) {
                                Icon(Icons.Filled.Layers, L.t("Cambiar tipo de mapa", "Change map style"), tint = OnSurface)
                            }
                            DropdownMenu(expanded = menuTipo, onDismissRequest = { menuTipo = false }) {
                                listOf(
                                    com.google.maps.android.compose.MapType.NORMAL to L.t("Estándar", "Standard"),
                                    com.google.maps.android.compose.MapType.SATELLITE to L.t("Satelital", "Satellite"),
                                    com.google.maps.android.compose.MapType.HYBRID to L.t("Híbrido", "Hybrid")
                                ).forEach { (tipo, nombre) ->
                                    DropdownMenuItem(
                                        text = { Text(nombre) },
                                        trailingIcon = { if (tipoMapa == tipo) Icon(Icons.Filled.Check, null) },
                                        onClick = { tipoMapa = tipo; menuTipo = false }
                                    )
                                }
                            }
                        }
                        Box(Modifier.width(1.dp).height(20.dp).background(OutlineVariant))
                        IconButton(enabled = !buscandoUbicacion, onClick = {
                            if (!com.example.rutautpnative.data.ubicacion.LocationService.estaAutorizado) {
                                aviso = L.t("Activa el permiso de ubicación para verte en el mapa.", "Turn on location permission to see yourself on the map.")
                                return@IconButton
                            }
                            buscandoUbicacion = true
                            com.example.rutautpnative.data.ubicacion.UbicacionUnaVez.solicitar(context, scope) { punto ->
                                buscandoUbicacion = false
                                if (punto != null) { aviso = null; mover(punto) }
                                else aviso = L.t("No pudimos obtener tu ubicación.", "We couldn't get your location.")
                            }
                        }) {
                            if (buscandoUbicacion) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Filled.MyLocation, L.t("Mi ubicación", "My location"), tint = OnSurface)
                        }
                        Box(Modifier.width(1.dp).height(20.dp).background(OutlineVariant))
                        IconButton(onClick = { mover(c) }) {
                            Icon(Icons.Filled.Place, L.t("Centrar en el lugar guardado", "Center on saved place"), tint = OnSurface)
                        }
                    }
                }
            }

            //----Ficha inferior----
            Surface(
                color = AppSurface, shadowElevation = 6.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            ) {
                Column(
                    Modifier.navigationBarsPadding().heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    aviso?.let { Text(it, style = BodyXs, color = OnSurfaceVariant) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.weight(1f)
                                .clickable(onClickLabel = if (fichaExpandida) L.t("Ocultar detalles", "Hide details") else L.t("Mostrar detalles", "Show details")) {
                                    fichaExpandida = !fichaExpandida
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(AcentoInterfaz.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                Icon(com.example.rutautpnative.ui.components.iconoParaLugar(lugar), null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(lugar.nombre, style = HeadlineSm, color = OnSurface)
                                if (fichaExpandida && lugar.direccion.isNotBlank()) Text(lugar.direccion, style = BodySm, color = OnSurfaceVariant)
                            }
                            Icon(if (fichaExpandida) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp, null, tint = OnSurfaceVariant)
                        }
                        if (!lugar.esFijo) {
                            IconButton(onClick = onEditar) { Icon(Icons.Filled.Edit, L.t("Editar lugar", "Edit place"), tint = OnSurfaceVariant) }
                            IconButton(onClick = { confirmarEliminar = true }) {
                                Icon(Icons.Filled.Delete, L.t("Quitar de mis lugares", "Remove from my places"), tint = OnSurfaceVariant)
                            }
                        }
                    }
                    if (fichaExpandida) {
                        if (lugar.esFijo || lugar.esFrecuente) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (lugar.esFijo) EtiquetaLugar(Icons.Filled.PushPin, L.t("Mi sede de trabajo", "My workplace"))
                            if (lugar.esFrecuente) EtiquetaLugar(Icons.Filled.Star, L.t("Frecuente", "Frequent"))
                        }
                        val habilitado = coordenada != null && !navegando
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { abrirDestino(transporte = false) }, enabled = habilitado,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)
                            ) {
                                Icon(Icons.Filled.Directions, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                Text(L.t("Cómo llegar", "How to get there"), style = BodySmMedium)
                            }
                            OutlinedButton(
                                onClick = { abrirDestino(transporte = true) }, enabled = habilitado,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.DirectionsBus, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                Text(L.t("Transporte cercano", "Nearby transit"), style = BodySmMedium, color = AcentoInterfaz)
                            }
                        }
                        Text(L.t("Líneas con paradero a menos de 300 m del lugar.", "Routes with a stop within 300 m of this place."),
                            style = BodyXs, color = OnSurfaceVariant)
                    }
                }
            }
        }
    }
    if (confirmarEliminar) AlertDialog(
        onDismissRequest = { confirmarEliminar = false },
        title = { Text(L.t("¿Quitar este lugar de guardados?", "Remove this saved place?")) },
        confirmButton = { TextButton(onClick = { confirmarEliminar = false; onEliminar() }) { Text(L.t("Quitar lugar", "Remove place"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmarEliminar = false }) { Text(L.t("Cancelar", "Cancel")) } }
    )
}

@Composable
private fun EtiquetaLugar(icono: androidx.compose.ui.graphics.vector.ImageVector, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
        Text(texto, style = BodyXsMedium, color = OnSurfaceVariant)
    }
}

/** «Línea guardada» como en iOS: insignia con la letra, datos del viaje, paraderos extremos y «Ver recorrido en el mapa». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LineaDetailSheet(ruta: RutaGTFS, onVerRecorrido: () -> Unit, onQuitar: () -> Unit, onDismiss: () -> Unit) {
    val tarjeta = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(L.t("Línea guardada", "Saved line"), style = HeadlineXs, color = OnSurface,
                modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo("linea.guardada")))
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                Icon(Icons.Filled.Close, L.t("Cerrar", "Close"), tint = AcentoInterfaz)
            }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // Resumen
            Column(tarjeta.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val tinta = if (ruta.color.luminance() > 0.179f) Color.Black else Color.White
                    Column(Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(ruta.color).clearAndSetSemantics {}.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        if (ruta.letraTransporte.isEmpty()) Icon(Icons.Filled.DirectionsBus, null, tint = tinta, modifier = Modifier.size(30.dp))
                        else {
                            Text(L.t("Letra", "Letter"), style = BodyXs.copy(fontWeight = FontWeight.Medium), color = tinta)
                            Text(ruta.letraTransporte, style = DisplayNumberMd, color = tinta, maxLines = 1)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(ruta.empresa, style = HeadlineSm, color = OnSurface, modifier = Modifier.semantics { heading() })
                        Text(L.t("Línea ", "Line ") + ruta.lineaConLetra, style = BodySm, color = OnSurfaceVariant)
                    }
                }
                Text(ruta.recorrido, style = BodySm, color = OnSurfaceVariant)
                HorizontalDivider(color = OutlineVariant.copy(alpha = .4f))
                FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Schedule, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(L.t("Frecuencia", "Frequency"), style = BodySm, color = OnSurfaceVariant)
                    }
                    Text(ruta.frecuenciaTexto, style = BodySmMedium, color = OnSurface)
                }
            }
            // Datos del viaje (2 columnas)
            val datos = listOf(
                Triple(Icons.Outlined.Schedule, L.t("Tiempo de viaje", "Travel time"), ruta.tiempoTexto),
                Triple(Icons.Outlined.Payments, L.t("Pasaje", "Fare"), ruta.precioTexto),
                Triple(Icons.Outlined.Place, L.t("Paraderos", "Stops"), ruta.paraderos.size.toString()),
                Triple(Icons.Filled.Route, L.t("Distancia", "Distance"), String.format(java.util.Locale.getDefault(), "%.1f km", ruta.distanciaKm)))
            Column(tarjeta.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                datos.chunked(2).forEach { par ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        par.forEach { (icono, etiqueta, valor) ->
                            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                                    Text(etiqueta, style = BodyXs, color = OnSurfaceVariant)
                                }
                                Text(valor, style = HeadlineSm.copy(fontFeatureSettings = "tnum"), color = OnSurface)
                            }
                        }
                    }
                }
            }
            // Paraderos extremos
            Column(tarjeta) {
                ParaderoExtremo(Icons.Outlined.TripOrigin, L.t("Paradero inicial", "First stop"), ruta.paradaInicioVisible)
                DivisorSeccion(68)
                ParaderoExtremo(Icons.Outlined.Flag, L.t("Paradero final", "Last stop"), ruta.paradaFinVisible)
            }
            // Quitar
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { AppHaptics.impacto(); onQuitar() }.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Delete, null, tint = AppError, modifier = Modifier.size(20.dp))
                Text(L.t("Quitar de guardados", "Remove from saved"), style = BodyMd, color = AppError)
            }
        }
        HorizontalDivider(color = OutlineVariant.copy(alpha = .4f))
        Box(Modifier.fillMaxWidth().background(AppSurface).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Button(onClick = onVerRecorrido, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)) {
                Icon(Icons.Outlined.Map, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                Text(L.t("Ver recorrido en el mapa", "View route on map"), style = HeadlineSm)
            }
        }
    }
}

@Composable
private fun ParaderoExtremo(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, nombre: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(SurfaceContainerLow), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(titulo, style = BodyXs, color = OnSurfaceVariant)
            Text(nombre, style = BodyMdMedium, color = OnSurface)
        }
    }
}

/** «Añadir línea» de iOS: cabecera con el total, buscador y catálogo; las guardadas aparecen marcadas. */
@Composable
internal fun AddLineaSheet(
    catalogo: List<RutaGTFS>,
    idsGuardados: Set<String>,
    onAgregar: (RutaGTFS) -> Unit,
    onDismiss: () -> Unit,
    cargando: Boolean = false,
    errorCatalogo: String? = null,
    onReintentar: () -> Unit = {}
) {
    var texto by remember { mutableStateOf("") }
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val indices = remember(catalogo) { catalogo.associate { it.id to com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta(it) } }
    val rutas = remember(catalogo, texto) {
        if (texto.isBlank()) catalogo else {
            val consulta = com.example.rutautpnative.data.gtfs.ConsultaRuta(texto, indices.values.map { it.letra }.toSet())
            catalogo.filter { indices[it.id]?.coincide(consulta) == true }
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = AppBackground) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) { Text(L.t("Cancelar", "Cancel"), style = BodyMd, color = AcentoInterfaz) }
                    Text(L.t("Añadir línea", "Add line"), style = HeadlineXs, color = OnSurface, modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo("linea.anadir")))
                }
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(L.t("Elige tu ruta", "Pick your route"), style = HeadlineSm, color = OnSurface, modifier = Modifier.semantics { heading() })
                        Text(L.t("Toca una línea para guardarla.", "Tap a line to save it."), style = BodySm, color = OnSurfaceVariant)
                    }
                    if (!cargando && errorCatalogo == null && catalogo.isNotEmpty()) Text("${rutas.size}", style = HeadlineBody.copy(fontFeatureSettings = "tnum"),
                        color = OnPrimaryContainer, modifier = Modifier.clip(CircleShape).background(PrimaryContainer).padding(12.dp)
                            .semantics { contentDescription = L.f("{0} rutas encontradas", "{0} routes found", rutas.size.toString()) })
                }
                // Buscador
                Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp))
                    .background(SurfaceContainerLowest).border(1.dp, OutlineVariant.copy(alpha = .4f), RoundedCornerShape(16.dp)).padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
                    androidx.compose.foundation.text.BasicTextField(texto, { texto = it }, singleLine = true, textStyle = BodySm.copy(color = OnSurface),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(AcentoInterfaz),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(autoCorrectEnabled = false, imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { foco.clearFocus() }),
                        modifier = Modifier.weight(1f).semantics { contentDescription = L.t("Buscar línea para guardar", "Search for a line to save") },
                        decorationBox = { campo -> Box { if (texto.isEmpty()) Text(L.t("Buscar línea, empresa o avenida", "Search line, company or avenue"), style = BodySm, color = OnSurfaceVariant); campo() } })
                    if (texto.isNotEmpty()) IconButton(onClick = { texto = "" }) { Icon(Icons.Filled.Cancel, L.t("Borrar búsqueda", "Clear search"), tint = OnSurfaceVariant) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when {
                        cargando -> EstadoCatalogo(null, L.t("Cargando rutas…", "Loading routes…"))
                        errorCatalogo != null -> {
                            EstadoCatalogo(Icons.Filled.Warning, errorCatalogo)
                            Button(onClick = onReintentar, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 44.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)) { Text(L.t("Reintentar", "Try again"), style = BodyMdMedium) }
                        }
                        catalogo.isEmpty() -> EstadoCatalogo(Icons.Filled.DirectionsBus, if (com.example.rutautpnative.data.gtfs.TransporteApp.rutasUTPPendientes)
                            com.example.rutautpnative.data.gtfs.TransporteApp.mensajePendiente else L.t("El catálogo no contiene líneas.", "The catalog contains no routes."))
                        rutas.isEmpty() -> EstadoCatalogo(Icons.Filled.Search, L.t("Sin coincidencias para ", "No matches for ") + "“$texto”")
                        else -> rutas.forEach { ruta ->
                            val guardada = ruta.id in idsGuardados
                            Box(Modifier.semantics { if (guardada) selected = true }) {
                                RutaOpcionCard(ruta, accion = if (guardada) AccionTarjetaRuta.GUARDADA else AccionTarjetaRuta.ANADIR) {
                                    if (!guardada) { foco.clearFocus(); AppHaptics.exito(); onAgregar(ruta) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstadoCatalogo(icono: androidx.compose.ui.graphics.vector.ImageVector?, mensaje: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icono == null) CircularProgressIndicator(color = AcentoInterfaz) else Icon(icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(32.dp))
        Text(mensaje, style = BodySm, color = OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
