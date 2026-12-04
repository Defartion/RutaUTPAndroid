package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.mapaDespuesDeControles
import com.example.rutautpnative.ui.components.ordenAccesiblePantalla

import android.widget.Toast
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
            if (reducir) camara.move(update) else runCatching { camara.animate(update, 300) }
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var textoBusqueda by remember { mutableStateOf("") }

    val indices = remember(catalogo) { catalogo.associate { it.id to com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta(it) } }
    val disponibles = remember(catalogo, idsGuardados, textoBusqueda) {
        val consulta = com.example.rutautpnative.data.gtfs.ConsultaRuta(textoBusqueda, indices.values.map { it.letra }.toSet())
        catalogo.filter { it.id !in idsGuardados && indices[it.id]?.coincide(consulta) == true }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(L.t("Añadir línea", "Add route"), style = HeadlineMd, color = OnSurface)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = textoBusqueda,
                onValueChange = { textoBusqueda = it },
                placeholder = { Text(L.t("Buscar línea, empresa o avenida", "Search route, company or avenue"), style = BodySm, color = OnSurfaceVariant) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant) },
                trailingIcon = {
                    if (textoBusqueda.isNotEmpty()) {
                        IconButton(onClick = { textoBusqueda = "" }) {
                            Icon(Icons.Filled.Close, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            if (cargando) {
                CircularProgressIndicator(Modifier.padding(20.dp))
                Text(L.t("Cargando líneas…", "Loading routes…"), style = BodySm)
            } else if (errorCatalogo != null) {
                Text(L.t("No se pudo cargar el catálogo.", "Could not load the catalog."), color = AppError)
                TextButton(onClick = onReintentar) { Text(L.t("Reintentar", "Try again")) }
            } else if (disponibles.isEmpty()) {
                Text(
                    if (textoBusqueda.isNotBlank()) L.t("No hay líneas que coincidan", "No matching routes") else L.t("No hay más líneas para agregar", "No more routes to add"),
                    style = BodySm,
                    color = OnSurfaceVariant
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    disponibles.forEach { ruta ->
                        com.example.rutautpnative.ui.components.RutaOpcionCard(ruta, accion = com.example.rutautpnative.ui.components.AccionTarjetaRuta.ANADIR) { onAgregar(ruta) }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// Estado de la geocodificación de la dirección (AddLugarSheet).
private enum class EstadoDireccion {
    SIN_BUSCAR,      // campo vacío o muy corto
    BUSCANDO,        // debounce/geocoder en vuelo
    ENCONTRADA,      // coordenada resuelta ✓
    NO_ENCONTRADA,   // el geocoder no la reconoció → ajustar en el mapa
    AJUSTADA         // el usuario la fijó manualmente en el mapa
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddLugarSheet(onSave: (LugarGuardado) -> Unit, onDismiss: () -> Unit, inicial: LugarGuardado? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nombre by remember { mutableStateOf(inicial?.nombre.orEmpty()) }
    var direccion by remember { mutableStateOf(inicial?.direccion.orEmpty()) }
    var categoria by remember { mutableStateOf(inicial?.categoria ?: CategoriaLugar.OTRO) }
    var icono by remember { mutableStateOf(inicial?.iconoPersonalizado) }
    var frecuente by remember { mutableStateOf(inicial?.esFrecuente ?: false) }
    var coordenada by remember { mutableStateOf(inicial?.let { lugar -> lugar.lat?.let { lat -> lugar.lon?.let { lon -> LatLng(lat, lon) } } }) }
    var estadoDireccion by remember { mutableStateOf(EstadoDireccion.SIN_BUSCAR) }
    var geocodeJob by remember { mutableStateOf<Job?>(null) }
    var mostrarPicker by remember { mutableStateOf(false) }

    // Geocodificación con debounce (puerto del AddLugarSheet de iOS: misma
    // consulta "direccion, Trujillo, Peru" y 0.7 s de espera). Una edición
    // invalida la coordenada anterior hasta resolver la nueva.
    fun programarBusqueda(texto: String) {
        geocodeJob?.cancel()
        val t = texto.trim()
        if (t.length < 5) {
            estadoDireccion = EstadoDireccion.SIN_BUSCAR
            if (coordenada != null) coordenada = null
            return
        }
        estadoDireccion = EstadoDireccion.BUSCANDO
        coordenada = null
        geocodeJob = scope.launch {
            delay(700)
            val punto = Geocodificacion.coordenadaDe("$t, Trujillo, Perú", context)
            coordenada = punto
            estadoDireccion = if (punto != null) EstadoDireccion.ENCONTRADA else EstadoDireccion.NO_ENCONTRADA
        }
    }

    // Solo se guarda con nombre + dirección + COORDENADA resuelta (o ajustada
    // en el mapa): sin coordenada no puede ser chip ni destino.
    val puedeGuardar = nombre.isNotBlank() && direccion.isNotBlank() && coordenada != null

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.fillMaxHeight(0.9f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(L.t("Guardar lugar", "Save place"), style = HeadlineMd, color = OnSurface)
            Spacer(Modifier.height(16.dp))
            Text(L.t("NOMBRE", "NAME"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                placeholder = { Text(L.t("Ej. Mi trabajo", "E.g. My job")) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(L.t("DIRECCIÓN", "ADDRESS"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = direccion,
                onValueChange = {
                    direccion = it
                    programarBusqueda(it)
                },
                placeholder = { Text(L.t("Ej. Av. España 123", "E.g. España Ave 123")) },
                trailingIcon = {
                    Icon(Icons.Filled.LocationOn, null, tint = OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Text(L.t("Categoría", "Category"), style = BodyMdMedium, modifier = Modifier.padding(top = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CategoriaLugar.entries.forEach { valor -> FilterChip(categoria == valor, { categoria = valor }, label = { Text(valor.etiqueta) }) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(frecuente, { frecuente = it }); Text(L.t("Lugar frecuente", "Frequent place"))
            }
            Text(L.t("Icono personalizado", "Custom icon"), style = BodyMdMedium)
            val iconos = listOf("favorite", "flag", "people", "pets", "local_pharmacy", "sports_soccer", "movie", "music_note", "star")
            iconos.chunked(5).forEach { fila -> Row {
                fila.forEach { valor ->
                    IconButton(onClick = { icono = if (icono == valor) null else valor }) {
                        Icon(com.example.rutautpnative.ui.components.iconoParaLugar(LugarGuardado(nombre = "", direccion = "", categoria = categoria, iconoPersonalizado = valor)), valor,
                            tint = if (icono == valor) AppPrimary else OnSurfaceVariant)
                    }
                }
            } }
            // Estado de la geocodificación (con coordenada visible).
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (estadoDireccion) {
                    EstadoDireccion.SIN_BUSCAR -> {}
                    EstadoDireccion.BUSCANDO -> {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AppPrimary)
                        Text(L.t("Buscando dirección…", "Looking up address…"), style = BodyXs, color = OnSurfaceVariant)
                    }
                    EstadoDireccion.ENCONTRADA -> {
                        Icon(Icons.Filled.CheckCircle, null, tint = AppPrimary, modifier = Modifier.size(14.dp))
                        Text(L.t("Dirección encontrada", "Address found"), style = BodyXs, color = OnSurfaceVariant)
                    }
                    EstadoDireccion.NO_ENCONTRADA -> {
                        Icon(Icons.Filled.Info, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                        Text(L.t("No la encontramos; ubícala en el mapa", "Couldn't find it; set it on the map"), style = BodyXs, color = OnSurfaceVariant)
                    }
                    EstadoDireccion.AJUSTADA -> {
                        Icon(Icons.Filled.CheckCircle, null, tint = AppPrimary, modifier = Modifier.size(14.dp))
                        Text(L.t("Ubicación ajustada en el mapa", "Location set on the map"), style = BodyXs, color = OnSurfaceVariant)
                    }
                }
            }
            coordenada?.let {
                Text("%.4f, %.4f".format(it.latitude, it.longitude), style = BodyXs, color = OnSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))
            // Ajuste manual en el mapa (equivale al mini-mapa tocable del iOS).
            OutlinedButton(
                onClick = { mostrarPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Map, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(L.t("Ubicar en el mapa", "Set on map"), style = BodyMdMedium, color = AppPrimary)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    // Botón señable (Fase 6): tarjeta 3 s y luego guarda.
                    com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia("guardado.guardar_lugar") {
                        val p = coordenada ?: return@ejecutarTrasVerSenia
                        onSave(LugarGuardado(
                            id = inicial?.id ?: java.util.UUID.randomUUID().toString(),
                            esFijo = inicial?.esFijo ?: false,
                            paraderoID = inicial?.paraderoID,
                            iconoPersonalizado = icono,
                            esFrecuente = frecuente,
                            nombre = nombre.ifBlank { "Nuevo lugar" },
                            direccion = direccion.ifBlank { "Sin dirección" },
                            categoria = categoria,
                            lat = p.latitude,
                            lon = p.longitude
                        ))
                    }
                },
                enabled = puedeGuardar,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)
            ) {
                Text(L.t("Guardar", "Save"), style = HeadlineSm, color = Color.White)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (mostrarPicker) {
        MapaUbicacionPicker(
            inicial = coordenada,
            titulo = L.t("Arrastra el mapa hasta el lugar", "Drag the map to the place"),
            textoConfirmar = L.t("Usar esta ubicación", "Use this location"),
            onConfirmar = { punto ->
                coordenada = punto
                estadoDireccion = EstadoDireccion.AJUSTADA
            },
            onCerrar = { mostrarPicker = false }
        )
    }
}
