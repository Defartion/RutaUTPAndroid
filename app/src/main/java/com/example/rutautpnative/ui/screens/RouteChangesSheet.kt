package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.tracking.MQTTConfiguration
import com.example.rutautpnative.data.tracking.RouteChangesService
import com.example.rutautpnative.data.tracking.RouteChangesStore
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

//----Sheet de cambios de ruta (puerto del RouteChangesSheet.swift)----
// Reportar o confirmar incidencias y consultar los avisos vigentes.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteChangesSheet(
    onDismiss: () -> Unit,
    rutaInicial: String? = null,
    avisoIds: Set<String> = emptySet()
) {
    val config = remember(com.example.rutautpnative.data.conexion.ConexionInstalacionStore.revision) { MQTTConfiguration.paraReportes() }
    val servicio by RouteChangesStore.servicio.collectAsState()

    val listo by (servicio?.listo ?: remember { MutableStateFlow(false) }).collectAsState()
    val todasAlertas by RouteChangesStore.alertas.collectAsState()
    val alertas = if (avisoIds.isEmpty()) todasAlertas else todasAlertas.filter { it.id in avisoIds }
    val quorum by (servicio?.quorum ?: remember { MutableStateFlow(RouteChangesService.MIN_CUENTAS_CONFIRMACION) }).collectAsState()
    val enviando by (servicio?.enviando ?: remember { MutableStateFlow(false) }).collectAsState()
    val resultado by (servicio?.resultado ?: remember { MutableStateFlow<String?>(null) }).collectAsState()

    // Catalogo GTFS para titulos de rutas (linea · variante · empresa).
    val rutas by produceState<List<RutaGTFS>>(emptyList()) {
        value = GTFSRepository.rutas()
    }
    fun rutaPorId(id: String): RutaGTFS? = rutas.firstOrNull { it.id == id }

    //----Estado del formulario----
    var rutaElegidaId by remember { mutableStateOf(rutaInicial) }
    var motivo by remember { mutableStateOf(RouteChangesService.MotivoCambio.OBRAS) }
    var punto by remember { mutableStateOf<LatLng?>(null) }
    var lugar by remember { mutableStateOf("") }
    var via by remember { mutableStateOf("") }
    var fin by remember { mutableStateOf<LatLng?>(null) }
    var mostrarPickerFin by remember { mutableStateOf(false) }
    var grabando by remember { mutableStateOf(false) }
    var trazo by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var path by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(rutaElegidaId, motivo) { path = null }
    val viaje by com.example.rutautpnative.data.tracking.PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    LaunchedEffect(grabando, viaje?.routeId, rutaElegidaId, motivo) {
        if (!grabando) return@LaunchedEffect
        if (viaje?.routeId != rutaElegidaId || !motivo.cambiaRecorrido) {
            grabando = false
            trazo = emptyList()
            return@LaunchedEffect
        }
        com.example.rutautpnative.data.ubicacion.LocationService.currentLocation().collect { loc ->
            if (!loc.hasAccuracy() || loc.accuracy > 50f || System.currentTimeMillis() - loc.time !in 0..20_000) return@collect
            val nuevo = LatLng(loc.latitude, loc.longitude)
            val anterior = trazo.lastOrNull()
            if (anterior == null || GTFSRepository.distanciaMetros(anterior, nuevo) >= 5) {
                trazo = trazo + nuevo
                if (trazo.size > 120) trazo = com.example.rutautpnative.data.geo.PolylineMatching.decimate(trazo, 90)
            }
        }
    }
    var mostrarSelectorRuta by remember { mutableStateOf(false) }
    var mostrarPickerMapa by remember { mutableStateOf(false) }
    var avisoMapaId by remember { mutableStateOf<String?>(null) }
    val avisoMapa = alertas.firstOrNull { it.id == avisoMapaId }
    LaunchedEffect(avisoMapa?.id) {
        if (avisoMapa == null) avisoMapaId = null
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    val rutaElegida = rutaElegidaId?.let { rutaPorId(it) }
    val puedeEnviar = config?.puedeContribuir == true && listo && !enviando && !grabando && rutaElegidaId != null && punto != null && lugar.trim().length >= 3

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .verticalScroll(scroll)
                .padding(bottom = 24.dp)
        ) {
            Text(L.t("Cambios de ruta", "Route changes"), style = HeadlineMd, color = OnSurface)
            Spacer(Modifier.height(12.dp))

            //----Estado del servicio----
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    if (listo) Icons.Filled.Wifi else Icons.Filled.CloudOff,
                    null, tint = if (listo) Tertiary else OnSurfaceVariant, modifier = Modifier.size(16.dp)
                )
                Text(
                    when {
                        !RouteChangesService.configurado ->
                            L.t("Canal MQTT no configurado en esta compilación.", "MQTT channel not configured in this build.")
                        config?.puedeContribuir == false -> L.t("Cuenta de solo lectura. Puedes consultar los reportes.", "Read-only account. You can view reports.")
                        listo -> L.t("Reportes compartidos en línea.", "Reports shared online.")
                        else -> L.t("Conectando… Puedes preparar el reporte sin conexión.", "Connecting… You can prepare the report offline.")
                    },
                    style = BodySm, color = OnSurfaceVariant
                )
            }

            //----Cambios confirmados por la comunidad----
            if (alertas.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(L.t("CAMBIOS CONFIRMADOS", "CONFIRMED CHANGES"), style = LabelCapsMd, color = OnSurfaceVariant)
                if (avisoIds.isNotEmpty()) Text(L.f("{0} líneas afectadas", "{0} affected lines", alertas.map { it.routeId }.distinct().size.toString()),
                    style = BodySm, color = OnSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("– – –", color = AppError)
                    Text(L.t("Tramo afectado", "Affected stretch"), style = BodyXs, modifier = Modifier.weight(1f))
                    Text("━━", color = Color(0xFF075DB5))
                    Text(L.t("Calle nueva", "New street"), style = BodyXs, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                alertas.forEach { alerta ->
                    val ruta = rutaPorId(alerta.routeId)
                    val motivoAlerta = alerta.motivo
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(32.dp).clip(CircleShape).background((ruta?.color ?: AppPrimary).copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text((ruta?.linea ?: alerta.routeId), style = LabelCapsMd, color = ruta?.color ?: AppPrimary)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${ruta?.linea ?: alerta.routeId} · ${ruta?.variante ?: ""} · ${ruta?.empresa ?: ""}".trim('·'),
                                        style = BodySmMedium, color = OnSurface, maxLines = 1
                                    )
                                    if (motivoAlerta != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(iconoMotivo(motivoAlerta), null, tint = colorMotivo(motivoAlerta), modifier = Modifier.size(14.dp))
                                            Text(etiquetaMotivo(motivoAlerta), style = BodySm, color = colorMotivo(motivoAlerta))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.LocationOn, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                                Text(alerta.place, style = BodySm, color = OnSurfaceVariant, maxLines = 1)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (alerta.simulated == true) L.t("Incidencia simulada para la presentación", "Simulated incident for the presentation")
                                else L.f("{0} cuentas", "{0} accounts", (alerta.confirmations).toString()) + " · " +
                                    L.t("vigente hasta", "valid until") + " ${alerta.vigenteHastaTexto}",
                                style = BodyXs, color = OnSurfaceVariant
                            )
                            alerta.via?.takeIf { it.isNotBlank() }?.let { viaActual ->
                                Text(L.f("Ahora va por {0}", "Now runs along {0}", viaActual), style = BodySm, color = OnSurface)
                            }
                            TextButton(onClick = { avisoMapaId = alerta.id }) {
                                Text(L.t("Ver en mapa", "View on map"))
                            }
                            if (alerta.simulated != true) TextButton(onClick = {
                                // Precarga el formulario con esta alerta y salta a el.
                                rutaElegidaId = alerta.routeId
                                motivo = motivoAlerta ?: motivo
                                lugar = alerta.place
                                punto = LatLng(alerta.lat, alerta.lon)
                                fin = alerta.coordenadaFin
                                via = alerta.via.orEmpty()
                                path = null
                                scope.launch { scroll.animateScrollTo(scroll.maxValue) }
                            }) {
                                Text(L.t("Ver lugar y confirmar", "View place and confirm"), style = LabelCapsMd, color = AppPrimary)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            //----Formulario: reportar o confirmar un cambio----
            if (motivo.cambiaRecorrido) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = via, onValueChange = { via = it.take(80) },
                    label = { Text(L.t("Vía alterna (opcional)", "Alternative street (optional)")) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                TextButton(onClick = { mostrarPickerFin = true }) {
                    Text(if (fin == null) L.t("Elegir dónde retoma la ruta", "Choose where the route resumes")
                        else L.t("Cambiar punto de regreso", "Change return point"))
                }
                if (fin != null) TextButton(onClick = { fin = null; path = null }) { Text(L.t("Quitar", "Remove")) }
                if (viaje?.routeId == rutaElegidaId && viaje != null) {
                    OutlinedButton(onClick = {
                        if (!grabando) { trazo = emptyList(); path = null; grabando = true }
                        else {
                            grabando = false
                            if (trazo.size >= 2 && GTFSRepository.distanciaMetros(trazo.first(), trazo.last()) >= 50 &&
                                trazo.zipWithNext().all { (a, b) -> GTFSRepository.distanciaMetros(a, b) <= 600 }) {
                                punto = trazo.first(); fin = trazo.last()
                                path = com.example.rutautpnative.data.directions.PolylineDecoder.encode(trazo)
                            }
                        }
                    }) { Text(if (grabando) L.t("Terminar grabación", "Stop recording") else L.t("Grabar desvío", "Record detour")) }
                    if (path != null) TextButton(onClick = { path = null }) { Text(L.t("Quitar recorrido grabado", "Remove recorded route")) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(L.t("REPORTAR O CONFIRMAR UN CAMBIO", "REPORT OR CONFIRM A CHANGE"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(10.dp))

            // Linea y ramal
            Text(L.t("Línea y ramal", "Line and branch"), style = LabelCapsSm, color = OnSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = rutaElegida?.let { "${it.linea}${if (it.variante.isNotEmpty()) " ${it.variante}" else ""}" }
                    ?: rutaElegidaId ?: "",
                onValueChange = {},
                readOnly = true,
                placeholder = { Text(L.t("Elige la línea afectada", "Pick the affected line"), style = BodySm) },
                trailingIcon = {
                    Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.fillMaxWidth().clickable { mostrarSelectorRuta = true },
                shape = RoundedCornerShape(12.dp),
                textStyle = BodySm.copy(color = OnSurface)
            )

            Spacer(Modifier.height(12.dp))

            // Motivo
            Text(L.t("¿Qué ocurre?", "What's going on?"), style = LabelCapsSm, color = OnSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RouteChangesService.MotivoCambio.entries.forEach { m ->
                    FilterChip(
                        selected = motivo == m,
                        onClick = { motivo = m },
                        label = { Text(etiquetaMotivo(m), style = BodyXs, maxLines = 1) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Punto afectado en el mapa
            Text(L.t("LUGAR AFECTADO", "AFFECTED SPOT"), style = LabelCapsSm, color = OnSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            if (punto != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = AppPrimary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "%.4f, %.4f".format(punto?.latitude ?: 0.0, punto?.longitude ?: 0.0),
                        style = BodySm, color = OnSurface, modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { punto = null }) {
                        Text(L.t("Quitar", "Remove"), style = LabelCapsMd, color = AppError)
                    }
                }
            }
            OutlinedButton(
                onClick = { mostrarPickerMapa = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Edit, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (punto == null) L.t("Marcar el punto en el mapa", "Mark the point on the map")
                    else L.t("Ajustar el punto", "Adjust the point"),
                    style = BodyMdMedium, color = AppPrimary
                )
            }

            Spacer(Modifier.height(12.dp))

            // Calle o referencia
            OutlinedTextField(
                value = lugar,
                onValueChange = { if (it.length <= 120) lugar = it },
                placeholder = { Text(L.t("Calle o referencia (obligatorio)", "Street or landmark (required)"), style = BodySm) },
                supportingText = {
                    Text("${lugar.length}/120", style = BodyXs, color = if (lugar.length >= 118) AppError else OnSurfaceVariant)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(16.dp))

            // Resultado del ultimo envio (recibo del backend).
            resultado?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CheckCircle, null, tint = Tertiary, modifier = Modifier.size(16.dp))
                    Text(it, style = BodySm, color = OnSurface)
                }
                Spacer(Modifier.height(10.dp))
            }

            Button(
                onClick = {
                    val p = punto ?: return@Button
                    val idRuta = rutaElegidaId ?: return@Button
                    servicio?.enviar(idRuta, motivo, p.latitude, p.longitude, lugar.trim(), via, fin, path)
                },
                enabled = puedeEnviar,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)
            ) {
                if (enviando) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text(L.t("Enviando…", "Sending…"), style = HeadlineSm, color = Color.White)
                } else {
                    Text(L.t("Reportar cambio", "Report change"), style = HeadlineSm, color = Color.White)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                L.f(
                    "Confirma solo si lo has visto. Un cambio se muestra en el mapa cuando lo reportan {0} cuentas distintas con el mismo motivo y en la misma zona. El tráfico vence a los 30 minutos, un choque a la hora, un cierre a las 12 horas y las obras o desvíos a las 24 horas; cada reporte nuevo los renueva. La vía alterna y el tramo los indica la comunidad.",
                    "Confirm only what you've seen. A change is shown on the map once {0} different accounts report the same reason in the same area. Traffic expires after 30 minutes, a crash after one hour, a closure after 12 hours and roadworks or detours after 24 hours; each new report renews them. The alternative street and the stretch come from the community.",
                    quorum.toString()
                ),
                style = BodyXs, color = OnSurfaceVariant
            )
        }
    }

    //----Selector de linea (buscador sobre el catalogo GTFS)----
    if (mostrarSelectorRuta) {
        SelectorRutaDialog(
            rutas = rutas,
            elegida = rutaElegidaId,
            onElegir = { rutaElegidaId = it; mostrarSelectorRuta = false },
            onCerrar = { mostrarSelectorRuta = false }
        )
    }

    //----Picker de punto en el mapa (pin central, arrastra el mapa)----
    if (mostrarPickerMapa) {
        MapaUbicacionPicker(
            inicial = punto,
            titulo = L.t("Arrastra el mapa hasta el lugar afectado", "Drag the map to the affected spot"),
            textoConfirmar = L.t("Usar este punto", "Use this point"),
            onConfirmar = { punto = it; path = null },
            onCerrar = { mostrarPickerMapa = false }
        )
    }
    if (mostrarPickerFin) MapaUbicacionPicker(inicial = fin ?: punto,
        titulo = L.t("Dónde retoma la ruta", "Where the route resumes"),
        textoConfirmar = L.t("Usar este punto", "Use this point"),
        onConfirmar = { fin = it; path = null }, onCerrar = { mostrarPickerFin = false })

    avisoMapa?.let { aviso ->
        key(aviso.id) {
            MapaAvisoRutaDialog(aviso = aviso, onCerrar = { avisoMapaId = null })
        }
    }
}

@Composable
private fun MapaAvisoRutaDialog(aviso: RouteChangesService.AlertaCambio, onCerrar: () -> Unit) {
    val posicion = aviso.coordenada
    val trayecto = remember(aviso.path, aviso.reason) { aviso.calleNueva }
    val puntos = remember(posicion, trayecto) { (trayecto + posicion).distinct() }
    val marcador = remember(posicion) { MarkerState(position = posicion) }
    val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(posicion, 16f) }
    var mapaListo by remember { mutableStateOf(false) }

    LaunchedEffect(mapaListo, puntos) {
        if (mapaListo && puntos.size > 1) {
            val limites = LatLngBounds.Builder().apply { puntos.forEach(::include) }.build()
            camara.move(CameraUpdateFactory.newLatLngBounds(limites, 40))
        }
    }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(aviso.place) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (aviso.simulated == true) Text(L.t("Demostración", "Demo"), style = BodySm)
                GoogleMap(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    cameraPositionState = camara,
                    uiSettings = MapUiSettings(mapToolbarEnabled = false),
                    onMapLoaded = { mapaListo = true }
                ) {
                    if (trayecto.size >= 2) {
                        Polyline(points = trayecto, color = Color(0xFF075DB5), width = 10f)
                    }
                    Marker(state = marcador, title = aviso.place)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
        }
    )
}

@Composable
private fun SelectorRutaDialog(
    rutas: List<RutaGTFS>,
    elegida: String?,
    onElegir: (String) -> Unit,
    onCerrar: () -> Unit
) {
    var texto by remember { mutableStateOf("") }
    val filtradas = remember(rutas, texto) {
        val q = texto.trim()
        if (q.isEmpty()) rutas
        else rutas.filter {
            it.linea.contains(q, true) || it.empresa.contains(q, true) ||
                it.recorrido.contains(q, true) || it.variante.contains(q, true)
        }
    }

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 40.dp)
                .background(AppSurface, RoundedCornerShape(20.dp))
                .padding(16.dp)
        ) {
            Text(L.t("Elige la línea afectada", "Pick the affected line"), style = HeadlineSm, color = OnSurface)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                placeholder = { Text(L.t("Buscar línea, empresa o avenida", "Search line, company or avenue"), style = BodySm) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                filtradas.forEach { ruta ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (ruta.id == elegida) PrimaryContainer else Color.Transparent)
                            .clickable { onElegir(ruta.id) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(ruta.color.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ruta.linea, style = LabelCapsMd, color = ruta.color)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${ruta.linea}${if (ruta.variante.isNotEmpty()) " ${ruta.variante}" else ""} · ${ruta.empresa}",
                                style = BodySmMedium, color = OnSurface, maxLines = 1
                            )
                            Text(ruta.recorrido, style = BodyXs, color = OnSurfaceVariant, maxLines = 1)
                        }
                        if (ruta.id == elegida) {
                            Icon(Icons.Filled.CheckCircle, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
