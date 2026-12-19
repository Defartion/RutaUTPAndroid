package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.TemaMapa
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import com.example.rutautpnative.ui.components.AppHaptics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.rutautpnative.data.*
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.tracking.*
import com.example.rutautpnative.navigation.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.example.rutautpnative.data.routing.RecorridoVigente
import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dot
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun SaludoSeguridad(fecha: Date? = null, zonaHoraria: TimeZone = TimeZone.getDefault()) {
    val contexto = LocalContext.current
    val ahora by produceState(fecha ?: Date(), fecha) { if (fecha == null) while (true) { delay(30_000); value = Date() } }
    val hora = Calendar.getInstance(zonaHoraria).apply { time = ahora }.get(Calendar.HOUR_OF_DAY)
    val saludo = when (hora) { in 5..11 -> L.t("Buenos días", "Good morning"); in 12..18 -> L.t("Buenas tardes", "Good afternoon"); else -> L.t("Buenas noches", "Good evening") }
    val idioma = Locale.forLanguageTag(L.codigo)
    // Plantilla «EEEE d MMMM» de iOS en el orden del idioma, con mayúscula en cada palabra.
    val textoFecha = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(idioma, "EEEEdMMMM"), idioma)
        .apply { timeZone = zonaHoraria }.format(ahora)
        .split(" ").joinToString(" ") { palabra -> palabra.replaceFirstChar { it.titlecase(idioma) } }
    // La hora sigue el formato de 12 o 24 horas del teléfono (plantilla «jmm» de iOS).
    val textoHora = android.text.format.DateFormat.getTimeFormat(contexto)
        .apply { timeZone = zonaHoraria }.format(ahora)
    val saludoYFecha: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(saludo, style = HeadlineBody, color = OnSurface)
            Text(textoFecha, style = BodySm, color = OnSurfaceVariant)
        }
    }
    val reloj: @Composable () -> Unit = { Text(textoHora, style = HeadlineSm, color = AcentoInterfaz, maxLines = 1, softWrap = false) }
    // Si la hora no cabe junto al saludo, baja bajo la fecha (ViewThatFits de iOS).
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
        if (LocalDensity.current.fontScale >= 1.5f || maxWidth < 260.dp) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { saludoYFecha(); reloj() }
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1f)) { saludoYFecha() }
            reloj()
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun AyudaRapidaSeguridad(onEmergencia: () -> Unit, onEditarContacto: () -> Unit, onReportar: () -> Unit) {
    val context = LocalContext.current
    val store = PreferenciasPerfilStore
    var llamar by remember { mutableStateOf(false) }
    val principal = ContactoEmergencia.telefonoValido(store.emergenciaNumero)
    val alternativo = ContactoEmergencia.telefonoValido(store.emergenciaAlternativo)?.takeIf { it != principal }
    val textoGrande = LocalDensity.current.fontScale >= 1.5f
    val nombre = store.emergenciaNombre.trim()
    val iniciales = nombre.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).map { it.first() }.joinToString("").uppercase()
    val relacion = Parentesco.desdeClave(store.emergenciaParentesco) ?: store.emergenciaParentesco
    val detalle = if (principal != null && nombre.isNotEmpty()) listOf(nombre, relacion).filter { it.isNotEmpty() }.joinToString(" · ")
        else L.t("Mi contacto", "My contact")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Emergencias: botón ancho con el teléfono y el texto alineados a la izquierda.
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).background(PrimaryFill)
            .clickable(role = Role.Button) { com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia("seguridad.emergencia", onEmergencia) }
            .clearAndSetSemantics { contentDescription = L.t("Llamar al 105 emergencias", "Call emergency services at 105"); role = Role.Button }
            .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Phone, null, tint = OnPrimaryFill, modifier = Modifier.size(20.dp))
            Text(L.t("Emergencias", "Emergency"), style = BodyMdMedium, color = OnPrimaryFill)
        }
        val contacto: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier) {
                Column(Modifier.fillMaxWidth().heightIn(min = 114.dp).clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada)
                    .combinedClickable(
                        onClickLabel = if (principal == null) L.t("Configura tu contacto de emergencia", "Set up your emergency contact") else nombre.ifEmpty { null },
                        onLongClickLabel = L.t("Editar contacto", "Edit contact"),
                        onLongClick = { AppHaptics.impacto(); onEditarContacto() }) {
                        AppHaptics.seleccion()
                        if (principal == null) onEditarContacto() else llamar = true
                    }
                    .semantics(mergeDescendants = true) {
                        contentDescription = if (principal == null) L.t("Añadir contacto", "Add contact") else L.t("Llamar a mi contacto", "Call my contact")
                        role = Role.Button
                    }
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(SurfaceContainerHigh), contentAlignment = Alignment.Center) {
                            if (principal != null && iniciales.isNotEmpty()) Text(iniciales, style = BodySmMedium, color = AcentoInterfaz, maxLines = 1)
                            else Icon(Icons.Filled.Person, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        if (principal == null) Icon(Icons.Filled.Add, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (principal == null) L.t("Añadir contacto", "Add contact") else L.t("Llamar", "Call"), style = BodyMdMedium, color = OnSurface)
                        Text(detalle, style = BodyXs, color = OnSurface)
                    }
                }
                // Lápiz aparte, solo con un contacto guardado.
                if (principal != null) IconButton(onClick = onEditarContacto, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(44.dp)) {
                    Icon(Icons.Filled.Edit, L.t("Editar contacto de emergencia", "Edit emergency contact"), tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                }
            }
        }
        val reportar: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.heightIn(min = 114.dp).clip(RoundedCornerShape(18.dp)).background(SurfaceContainerLowest)
                .clickable(role = Role.Button) { com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia("seguridad.reportar", onReportar) }
                .padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(Icons.Filled.WarningAmber, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                Text(L.t("Reportar", "Report"), style = BodyMdMedium, color = OnSurface)
            }
        }
        if (textoGrande) { contacto(Modifier.fillMaxWidth()); reportar(Modifier.fillMaxWidth()) }
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            contacto(Modifier.weight(1f)); reportar(Modifier.weight(1f))
        }
    }
    if (llamar) AlertDialog(onDismissRequest = { llamar = false }, title = { Text(L.t("Llamar a mi contacto", "Call my contact")) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(listOfNotNull(nombre.ifEmpty { null }, principal, alternativo?.let { L.t("Teléfono alternativo", "Alternate phone") + ": " + it }).joinToString("\n"))
            alternativo?.let { numero -> TextButton(onClick = { llamar = false; marcarTelefono(context, numero) }) { Text(L.t("Llamar al otro número", "Call the alternate number")) } }
            // Contactos 2 y 3; el principal sigue arriba (beacb63 de iOS).
            ContactosEmergenciaStore.llamables.filter { it.ranura > 0 }.forEach { otro ->
                TextButton(onClick = { llamar = false; otro.numero?.let { marcarTelefono(context, it) } }) { Text(L.t("Llamar a ", "Call ") + otro.nombreVisible) }
            } } },
        confirmButton = { TextButton(onClick = { llamar = false; principal?.let { marcarTelefono(context, it) } }) { Text(L.t("Llamar", "Call")) } },
        dismissButton = { TextButton(onClick = { llamar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

/** Vigencia del aviso como en iOS: cuentas y hora límite, o «simulada». */
internal fun detalleVigencia(aviso: RouteChangesService.AlertaCambio): String =
    if (aviso.simulated == true) L.t("Incidencia simulada para la presentación", "Simulated incident for the presentation")
    else L.f("{0} cuentas · hasta {1}", "{0} accounts · until {1}", aviso.confirmations.toString(), aviso.vigenteHastaTexto)

/// Consulta el mismo canal de cambios de ruta que Reportar, sin GPS ni
/// notificaciones. Las líneas salen de Guardado y del viaje activo.
@Composable
internal fun AvisosLineasSeguridad(router: AppRouter, rutas: List<RutaGTFS>) {
    val referencias by LineasGuardadasStore.observar().collectAsState(initial = emptyList())
    val invalidas by LineasGuardadasStore.datosInvalidos.collectAsState()
    val activa by PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    val iniciada by PassiveTrackingCoordinator.viajeIniciadoEn.collectAsState()
    val rutaActiva = if (iniciada != null) activa else null
    val ids = (if (invalidas) emptySet() else referencias.map { it.routeId }.toSet()) + setOfNotNull(rutaActiva?.routeId)
    val servicio by RouteChangesStore.servicio.collectAsState()
    val listo by (servicio?.listo ?: remember { MutableStateFlow(false) }).collectAsState()
    val alertas by RouteChangesStore.alertas.collectAsState()
    val avisos = if (!listo) emptyList() else alertas.filter { it.routeId in ids }
        .sortedWith(compareBy<RouteChangesService.AlertaCambio> { it.routeId != rutaActiva?.routeId }.thenBy { it.expiresAt }.thenBy { it.id })
    var mostrarTodos by remember { mutableStateOf(false) }
    var seleccionado by remember { mutableStateOf<RouteChangesService.AlertaCambio?>(null) }
    val scope = rememberCoroutineScope()
    fun tituloLinea(id: String) = rutas.firstOrNull { it.id == id }?.lineaConLetra
        ?: rutaActiva?.takeIf { it.routeId == id }?.linea ?: L.t("Línea guardada", "Saved line")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(L.t("Avisos de tus líneas", "Your line alerts"), style = HeadlineSm, color = OnSurface, modifier = Modifier.semantics { heading() })
            Text(L.t("Tus guardadas y tu viaje activo", "Your saved lines and active trip"), style = BodySm, color = OnSurfaceVariant)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada)) {
            if (invalidas) {
                EstadoAvisos(L.t("No pudimos leer tus líneas guardadas", "Couldn't read your saved lines"),
                    L.t("Reintenta la lectura para incluirlas en los avisos.", "Try reading them again to include them in alerts."),
                    Icons.Filled.BookmarkRemove, L.t("Reintentar", "Retry")) { scope.launch { LineasGuardadasStore.cargar() } }
                if (ids.isNotEmpty()) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = OutlineVariant.copy(alpha = .45f))
            }
            when {
                ids.isEmpty() -> if (!invalidas) EstadoAvisos(L.t("Empieza con tus líneas", "Start with your lines"),
                    L.t("Guarda una línea para ver sus obras, cierres y desvíos aquí.", "Save a line to see its roadworks, closures and detours here."),
                    Icons.Filled.DirectionsBus, L.t("Elegir líneas", "Choose lines")) { router.navigate(AppScreen.Guardado) }
                !listo -> EstadoAvisos(L.t("Sin información actualizada", "No up-to-date information"),
                    L.t("No podemos consultar los avisos ahora. Se actualizarán al conectar.", "We can't check alerts now. They'll update when connected."),
                    Icons.Filled.WifiOff, L.t("Actualizar", "Refresh")) { servicio?.stop(); servicio?.start() }
                avisos.isEmpty() -> EstadoAvisos(L.t("Sin avisos vigentes", "No current alerts"),
                    L.t("No hay avisos confirmados para tus líneas ahora.", "No confirmed alerts for your lines right now."),
                    Icons.Outlined.Notifications, null) {}
                else -> {
                    val visibles = if (mostrarTodos) avisos else avisos.take(2)
                    visibles.forEachIndexed { i, aviso ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = OutlineVariant.copy(alpha = .45f))
                        FilaAvisoLinea(aviso, tituloLinea(aviso.routeId), aviso.routeId == rutaActiva?.routeId) {
                            AppHaptics.impacto(); seleccionado = aviso
                        }
                    }
                    if (avisos.size > 2) {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = OutlineVariant.copy(alpha = .45f))
                        TextButton(onClick = { mostrarTodos = !mostrarTodos }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(if (mostrarTodos) L.t("Ver menos", "Show less") else L.f("Ver todos los avisos ({0})", "View all alerts ({0})", avisos.size.toString()),
                                style = BodySmMedium, color = AcentoInterfaz)
                        }
                    }
                }
            }
        }
        if (listo && avisos.isNotEmpty()) Text(L.t("Reportes de la comunidad", "Community reports"), style = BodyXs, color = OnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp))
    }
    seleccionado?.let { inicial ->
        AvisoLineaMapa(inicial, tituloLinea(inicial.routeId), rutas.firstOrNull { it.id == inicial.routeId }) { seleccionado = null }
    }
}

@Composable
private fun EstadoAvisos(titulo: String, detalle: String, icono: ImageVector, accion: String?, onAccion: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
        Text(titulo, style = BodyMdMedium, color = OnSurface)
        Text(detalle, style = BodySm, color = OnSurfaceVariant)
        if (accion != null) OutlinedButton(onClick = onAccion) { Text(accion, style = BodySmMedium, color = AcentoInterfaz) }
    }
}

@Composable
private fun FilaAvisoLinea(aviso: RouteChangesService.AlertaCambio, linea: String, enViaje: Boolean, onClick: () -> Unit) {
    val motivo = aviso.motivo
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(linea, style = BodySmMedium, color = AcentoInterfaz)
        if (enViaje) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.DirectionsBus, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
            Text(L.t("En tu viaje", "On your trip"), style = BodyXs, color = OnSurfaceVariant)
        }
        if (motivo != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(iconoMotivo(motivo), null, tint = OnSurface, modifier = Modifier.size(20.dp))
            Text(etiquetaMotivo(motivo), style = HeadlineXs, color = OnSurface)
        }
        Text(aviso.place, style = BodySm, color = OnSurfaceVariant)
        aviso.via?.trim()?.takeIf { it.isNotEmpty() }?.let { Text(L.f("Ahora va por {0}", "Now runs along {0}", it), style = BodySmMedium, color = OnSurface) }
        Text(detalleVigencia(aviso), style = BodyXs, color = OnSurfaceVariant)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.Map, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
            Text(L.t("Ver en mapa", "View on map"), style = BodySmMedium, color = AcentoInterfaz)
        }
    }
}

/// «Lugar del aviso»: el punto afectado y, si el aviso dice dónde retoma, el
/// tramo punteado que la línea deja de recorrer. Nunca calcula una ruta.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AvisoLineaMapa(inicial: RouteChangesService.AlertaCambio, linea: String, ruta: RutaGTFS?, onCerrar: () -> Unit) {
    val servicio by RouteChangesStore.servicio.collectAsState()
    val listo by (servicio?.listo ?: remember { MutableStateFlow(false) }).collectAsState()
    val alertas by RouteChangesStore.alertas.collectAsState()
    val aviso = alertas.firstOrNull { it.id == inicial.id } ?: inicial
    val vigente = listo && alertas.any { it.id == inicial.id }
    val motivo = aviso.motivo
    val tramo = remember(aviso, ruta) { ruta?.let { RecorridoVigente.tramo(aviso, it) }.orEmpty() }
    val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(aviso.coordenada, 16f) }
    LaunchedEffect(aviso.lat, aviso.lon) { camara.position = CameraPosition.fromLatLngZoom(aviso.coordenada, 16f) }
    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(64.dp))
            Text(L.t("Lugar del aviso", "Alert location"), style = HeadlineXs, color = OnSurface, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).then(recordarFocoDeTitulo()))
            TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close"), style = BodyMdMedium, color = AcentoInterfaz) }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(linea, style = BodySmMedium, color = AcentoInterfaz)
            if (motivo != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(iconoMotivo(motivo), null, tint = OnSurface, modifier = Modifier.size(26.dp))
                Text(etiquetaMotivo(motivo), style = HeadlineMd, color = OnSurface)
            }
            Text(aviso.place, style = BodyMd, color = OnSurfaceVariant)
            aviso.via?.trim()?.takeIf { it.isNotEmpty() }?.let { via ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AltRoute, null, tint = OnSurface, modifier = Modifier.size(20.dp))
                    Text(L.f("Ahora va por {0}", "Now runs along {0}", via), style = BodyMdMedium, color = OnSurface)
                }
            }
            GoogleMap(modifier = Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(20.dp)),
                cameraPositionState = camara,
                uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false, compassEnabled = true)) {
                TemaMapa()
                if (tramo.size >= 2 && motivo != null) Polyline(points = tramo, color = colorMotivo(motivo), width = 14f,
                    pattern = listOf(Dot(), Gap(24f)), jointType = JointType.ROUND)
                Marker(state = MarkerState(position = aviso.coordenada), title = motivo?.let { etiquetaMotivo(it) })
            }
            if (tramo.size >= 2) Text(L.t("El tramo punteado del mapa es el que la línea deja de recorrer.",
                "The dotted stretch on the map is the part the line no longer covers."), style = BodyXs, color = OnSurfaceVariant)
            if (vigente) Text(detalleVigencia(aviso), style = BodySm, color = OnSurfaceVariant)
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Info, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                Text(if (listo) L.t("Este aviso ya no está vigente", "This alert is no longer current") else L.t("Sin información actualizada", "No up-to-date information"),
                    style = BodySm, color = OnSurfaceVariant)
            }
            Text(L.t("Reportes de la comunidad", "Community reports"), style = BodyXs, color = OnSurfaceVariant)
        }
    }
}
