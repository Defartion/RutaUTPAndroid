package com.example.rutautpnative.ui.screens.mapa

import com.example.rutautpnative.ui.components.animarCamara
import com.example.rutautpnative.ui.components.TemaMapa
import com.example.rutautpnative.ui.components.mapaDespuesDeControles
import com.example.rutautpnative.ui.components.ordenAccesiblePantalla

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.rutautpnative.data.geo.Geocodificacion
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.tracking.EstadoOcupacion
import com.example.rutautpnative.data.tracking.GeometriaRutaDeteccion
import com.example.rutautpnative.data.tracking.MQTTObservationPublisher
import com.example.rutautpnative.data.tracking.PassiveTrackingCoordinator
import com.example.rutautpnative.data.tracking.PuntoSubida
import com.example.rutautpnative.data.tracking.RouteCandidateMatcher
import com.example.rutautpnative.data.ubicacion.UbicacionUnaVez
import com.example.rutautpnative.data.ubicacion.UbicacionPuntual
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

//----Flujo "¿Ya subiste? Confirma tu línea" (Fase 9)----
// Puerto de BusOccupancyPanel.swift + MapaViajeOverlay.swift:
//   - TarjetaInvitacionAbordaje: invitacion permanente del resumen del mapa.
//   - HojaConfirmacionAbordaje: la pregunta ("Sí, ya subí" / recordarme /
//     "Todavía no") que continua en el selector de linea.
//   - ContenidoSeleccionViaje: lineas cercanas primero, busqueda, letra del
//     transporte, "¿Dónde subiste?" (texto + mapa) y "¿Qué tan lleno va?".
//   - MapaPuntoSubida: mapa del punto de subida sobre el shape de la linea.
//   - AvisoViajeIniciado + TarjetaContribucionViaje + HojaDetallesViaje:
//     el viaje activo sobre el mapa, con ocupacion, estado, cambio de linea
//     y "Finalizar viaje".

/// Invitacion permanente del panel de resumen (invitacionConfirmarViaje iOS):
/// accesible aunque se cierre el aviso automatico.
@Composable
fun TarjetaInvitacionAbordaje(onConfirmarAbordo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceContainerLow)
            .clickable { onConfirmarAbordo() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(Icons.Filled.DirectionsBus, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(L.t("¿Ya subiste?", "Already on board?"), style = BodySmMedium, color = OnSurface)
            Text(L.t("Confirma tu línea", "Confirm your line"), style = BodyXs, color = OnSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

/// Pregunta tras encontrar una ruta; responder no conserva el itinerario.
/// "Sí, ya subí" continua en el selector de linea dentro de la misma hoja.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaConfirmacionAbordaje(
    rutaSugeridaID: String?,
    itinerario: com.example.rutautpnative.data.routing.TransitPlanner.Plan? = null,
    onRecordarMasTarde: () -> Unit,
    onCerrar: () -> Unit
) {
    var eligiendoLinea by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface) {
        if (eligiendoLinea) {
            ContenidoSeleccionViaje(
                rutaSugeridaID = rutaSugeridaID,
                itinerario = itinerario,
                onComenzar = { onCerrar() },
                onCancelar = { eligiendoLinea = false }
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(PrimaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.DirectionsBus, null, tint = OnPrimaryContainer, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    L.t("¿Ya te encuentras en el transporte público?", "Are you already on public transport?"),
                    style = HeadlineSm, color = OnSurface,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    L.t(
                        "Si ya subiste, confirma la línea que tomaste. Si aún no, puedes seguir viendo tu ruta.",
                        "If you've boarded, confirm your line. Otherwise, keep viewing your route."
                    ),
                    style = BodySm, color = OnSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { eligiendoLinea = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)
                ) {
                    Text(L.t("Sí, ya subí", "Yes, I'm on board"), style = HeadlineXs, color = Color.White)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onRecordarMasTarde(); onCerrar() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.AccessTime, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L.t("Recordarme en 2 minutos", "Remind me in 2 minutes"), style = BodyMdMedium, color = AppPrimary)
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onCerrar, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                    Text(L.t("Todavía no", "Not yet"), style = BodyMdMedium)
                }
            }
        }
    }
}

/// Selector de linea (TripSelectionSheet iOS): cercanas primero cuando hay
/// ubicacion, busqueda por linea/empresa/ramal, y el formulario del viaje
/// con lugar de subida y ocupacion.
@Composable
fun ContenidoSeleccionViaje(
    rutaSugeridaID: String?,
    /// Viaje planificado: su paradero sirve de subida si la ubicación no sirve.
    itinerario: com.example.rutautpnative.data.routing.TransitPlanner.Plan? = null,
    onComenzar: () -> Unit,
    onCancelar: () -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val consentimiento by PassiveTrackingCoordinator.consentimiento.collectAsState()
    val configurado by PassiveTrackingCoordinator.publicadorConfigurado.collectAsState()
    val ubicacion by PassiveTrackingCoordinator.ubicacionReciente.collectAsState()

    var rutas by remember { mutableStateOf<List<RutaGTFS>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var errorCarga by remember { mutableStateOf<String?>(null) }
    var seleccionada by remember { mutableStateOf<RutaGTFS?>(null) }
    var busqueda by remember { mutableStateOf("") }

    // Formulario del viaje declarado.
    var lugarSubida by remember { mutableStateOf("") }
    var puntoSubida by remember { mutableStateOf<PuntoSubida?>(null) }
    var ocupacionElegida by remember { mutableStateOf("") }   // "" = prefiero no indicar
    var mostrarMapaSubida by remember { mutableStateOf(false) }
    var mostrarConsentimiento by remember { mutableStateOf(false) }
    var tareaDireccion by remember { mutableStateOf<Job?>(null) }
    /// De dónde salió un punto que la persona no eligió en el mapa; null si lo
    /// eligió en el mapa o si todavía no hay punto (d2a5fed de iOS).
    var origenPunto by remember { mutableStateOf<OrigenPuntoAutomatico?>(null) }
    /// La ubicación actual quedó lejos de la línea: la nota explica por qué no
    /// se marcó, en lugar de prometer que se usará.
    var distanciaUbicacionALinea by remember { mutableStateOf<Double?>(null) }
    /// La persona quitó el punto: no volver a poner su ubicación actual.
    var puntoQuitado by remember { mutableStateOf(false) }
    /// «Comenzar a ayudar» espera unos segundos una ubicación para la subida.
    var esperandoUbicacion by remember { mutableStateOf(false) }
    var tareaInicio by remember { mutableStateOf<Job?>(null) }
    val necesitaPuntoAutomatico = puntoSubida == null && !puntoQuitado

    /// La calle del punto marcado es un RELLENO, no un cierre: el campo sigue
    /// editable porque la calle del sistema no siempre es la que el usuario
    /// reconoce (iOS idem). Se cancela la geocodificacion anterior al mover el
    /// punto otra vez.
    fun escribirDireccion(punto: PuntoSubida) {
        tareaDireccion?.cancel()
        tareaDireccion = scope.launch {
            val nombre = Geocodificacion.direccionDe(LatLng(punto.latitude, punto.longitude), contexto)
            if (nombre != null) lugarSubida = nombre.take(120)
        }
    }

    /// Guarda la ubicación actual como subida si la persona no eligió otra y la
    /// lectura queda junto a la línea: lejos de ella no se sube a este micro.
    fun usarUbicacionActual(lectura: LatLng, ruta: RutaGTFS, escribirReferencia: Boolean): Boolean {
        if (puntoSubida != null || puntoQuitado || seleccionada?.id != ruta.id) return false
        val distancia = distanciaALinea(lectura, ruta)
        if (distancia == null || distancia > DISTANCIA_MAXIMA_SUBIDA_M) {
            distanciaUbicacionALinea = distancia
            return false
        }
        val punto = PuntoSubida(lectura.latitude, lectura.longitude)
        puntoSubida = punto
        origenPunto = OrigenPuntoAutomatico.UBICACION_ACTUAL
        distanciaUbicacionALinea = null
        // Nunca reemplazar una referencia escrita por la persona.
        if (escribirReferencia && lugarSubida.isBlank()) escribirDireccion(punto)
        return true
    }

    /// Paradero donde el viaje planificado sube a esta línea, también en el transbordo.
    fun paraderoPlanificado(ruta: RutaGTFS): com.example.rutautpnative.data.gtfs.ParaderoGTFS? {
        val plan = itinerario ?: return null
        if (plan.ruta.id == ruta.id) return plan.board
        return plan.transbordo?.takeIf { it.ruta.id == ruta.id }?.board
    }

    /// Con un viaje planificado, su paradero queda como subida cuando la
    /// ubicación actual no sirve: lejos de la línea, imprecisa o sin permiso.
    /// Está sobre la línea y es donde la guía indicó subir.
    fun usarParaderoPlanificado(ruta: RutaGTFS, escribirReferencia: Boolean) {
        if (puntoSubida != null || puntoQuitado || seleccionada?.id != ruta.id) return
        val paradero = paraderoPlanificado(ruta) ?: return
        val punto = PuntoSubida(paradero.lat, paradero.lon)
        puntoSubida = punto
        origenPunto = OrigenPuntoAutomatico.PARADERO_DEL_VIAJE
        // Nunca reemplazar una referencia escrita por la persona.
        if (lugarSubida.isNotBlank()) return
        val nombre = com.example.rutautpnative.data.gtfs.GTFSNombreParser.nombreRegistrado(paradero.nombre)
        if (nombre != null) {
            tareaDireccion?.cancel()
            lugarSubida = nombre.take(120)
        } else if (escribirReferencia) escribirDireccion(punto)
    }

    /// La ubicación actual si sirve como subida; si no, el paradero del viaje.
    fun usarPuntoAutomatico(lectura: LatLng?, ruta: RutaGTFS, escribirReferencia: Boolean) {
        if (lectura != null && usarUbicacionActual(lectura, ruta, escribirReferencia)) return
        usarParaderoPlanificado(ruta, escribirReferencia)
    }

    /// Mientras llegaba la ubicación pudo cambiar la línea: entonces no empieza.
    fun iniciarViaje(ruta: RutaGTFS) {
        if (seleccionada?.id != ruta.id) return
        val geo = GeometriaRutaDeteccion.desde(ruta) ?: return
        val ocupacion = when (ocupacionElegida) {
            "empty" -> EstadoOcupacion.VACIO
            "space" -> EstadoOcupacion.CON_ESPACIO
            "full" -> EstadoOcupacion.LLENO
            else -> null
        }
        PassiveTrackingCoordinator.iniciarViajeDeclarado(geo, ocupacion, lugarSubida, puntoSubida)
        onComenzar()
    }

    /// Sin otro lugar marcado, la ubicación actual queda como punto de subida.
    /// Con el GPS encendido un fix llega en segundos; si no llega, el viaje
    /// empieza igual: la subida nunca bloquea la contribución.
    fun comenzarViaje(ruta: RutaGTFS) {
        if (esperandoUbicacion) return
        if (!(puntoSubida == null && !puntoQuitado)) {
            iniciarViaje(ruta)
            return
        }
        // Con viaje planificado no se espera al GPS: sin una lectura reciente,
        // su paradero sirve de inmediato.
        if (!UbicacionPuntual.precisaConcedida(contexto) || paraderoPlanificado(ruta) != null) {
            scope.launch {
                usarPuntoAutomatico(UbicacionPuntual.reciente(contexto), ruta, escribirReferencia = false)
                iniciarViaje(ruta)
            }
            return
        }
        esperandoUbicacion = true
        tareaInicio = scope.launch {
            val lectura = UbicacionPuntual.obtener(contexto, timeoutMs = 4_000)
            esperandoUbicacion = false
            usarPuntoAutomatico(lectura, ruta, escribirReferencia = false)
            iniciarViaje(ruta)
        }
    }

    // Al elegir la línea la ubicación actual ya aparece como subida: la persona
    // la ve y puede cambiarla o quitarla antes de comenzar (00603f1 de iOS).
    LaunchedEffect(seleccionada?.id) {
        tareaDireccion?.cancel()
        tareaInicio?.cancel()
        esperandoUbicacion = false
        puntoSubida = null
        lugarSubida = ""
        origenPunto = null
        distanciaUbicacionALinea = null
        puntoQuitado = false
        val ruta = seleccionada ?: return@LaunchedEffect
        // Con viaje planificado no se espera al GPS (d2a5fed de iOS).
        val lectura = if (paraderoPlanificado(ruta) != null) UbicacionPuntual.reciente(contexto)
            else UbicacionPuntual.obtener(contexto, timeoutMs = 8_000)
        usarPuntoAutomatico(lectura, ruta, escribirReferencia = true)
    }

    LaunchedEffect(Unit) {
        cargando = true
        errorCarga = null
        val feed = withContext(Dispatchers.Default) { GTFSRepository.rutas() }
        rutas = if (ubicacion != null) {
            val ubic = ubicacion!!
            withContext(Dispatchers.Default) {
                val distancias = feed.associate { ruta ->
                    ruta.id to (GeometriaRutaDeteccion.desde(ruta)?.let { geo ->
                        RouteCandidateMatcher.emparejamientoMasCercano(ubic.latitude, ubic.longitude, -1.0, listOf(geo))
                            ?.distanciaRuta
                    } ?: Double.MAX_VALUE)
                }
                feed.sortedBy { distancias[it.id] ?: Double.MAX_VALUE }
            }
        } else {
            feed.sortedBy { it.linea }
        }
        if (rutaSugeridaID != null) seleccionada = rutas.firstOrNull { it.id == rutaSugeridaID }
        cargando = false
    }

    DisposableEffect(Unit) {
        onDispose { tareaDireccion?.cancel(); tareaInicio?.cancel() }
    }

    val ruta = seleccionada
    if (ruta == null) {
        //----Lista de lineas: cercanas primero + busqueda----
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    placeholder = { Text(L.t("Línea o empresa", "Line or operator"), style = BodyMd) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = BodyMd.copy(color = OnSurface)
                )
                TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel")) }
            }
            Text(
                if (ubicacion == null) L.t("Elige la línea que tomaste", "Choose your line")
                else L.t("Líneas cercanas primero", "Nearby lines first"),
                style = LabelCapsMd, color = OnSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            when {
                cargando -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AppPrimary)
                    Text(L.t("Cargando líneas…", "Loading lines…"), style = BodySm, color = OnSurfaceVariant)
                }
                errorCarga != null -> Column(Modifier.padding(20.dp)) {
                    Text(errorCarga ?: "", style = BodySm, color = OnSurfaceVariant)
                }
                rutas.isEmpty() -> Text(
                    L.t("El catálogo no contiene líneas.", "The catalog contains no lines."),
                    style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(20.dp)
                )
                else -> {
                    val consulta = busqueda.trim()
                    val filtradas = rutas.filter { r ->
                        consulta.isEmpty() || "${r.linea} ${r.empresa} ${r.variante}"
                            .contains(consulta, ignoreCase = true)
                    }
                    if (filtradas.isEmpty()) {
                        Text(L.t("No encontramos esa línea.", "No matching line found."),
                            style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(20.dp))
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                            items(filtradas.size) { i ->
                                val r = filtradas[i]
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { seleccionada = r }
                                        .padding(horizontal = 20.dp, vertical = 12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(r.color)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(L.t("Línea", "Line") + " ${r.linea}", style = BodyMdMedium, color = OnSurface)
                                        Text("${r.empresa} · ${r.variante}", style = BodyXs, color = OnSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    } else {
        //----Formulario del viaje declarado----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Estoy en un micro", "I'm on a bus"), style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f))
                TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel")) }
            }
            Spacer(Modifier.height(12.dp))

            // Contribucion apagada: ofrecer activarla con consentimiento.
            if (!consentimiento) {
                if (configurado) {
                    Button(
                        onClick = { mostrarConsentimiento = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)
                    ) {
                        Text(L.t("Activar Ayudar con ubicaciones", "Turn on Help with locations"), style = BodyMdMedium, color = Color.White)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        L.t(
                            "Para contribuir con tu viaje, activa esta opción y concede los permisos de ubicación y movimiento.",
                            "To contribute your trip, enable this option and grant location and motion permissions."
                        ),
                        style = BodyXs, color = OnSurfaceVariant
                    )
                } else {
                    Text(
                        L.t(
                            "Esta instalación aún no tiene habilitada la contribución de viajes. Puedes seguir consultando la ruta en el mapa.",
                            "Trip contributions aren't configured on this installation yet. You can still view your route on the map."
                        ),
                        style = BodySm, color = OnSurfaceVariant
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
            if (consentimiento) {
                SelectorSegundoPlano()
                Spacer(Modifier.height(14.dp))
            }

            Text(L.t("TU TRANSPORTE PÚBLICO", "YOUR PUBLIC TRANSPORT"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(L.t("Línea", "Line") + " ${ruta.linea}", style = HeadlineSm, color = OnSurface)
            Text(ruta.empresa, style = BodySm, color = OnSurfaceVariant)
            Text(
                L.t("Letra del transporte:", "Transport letter:") + " " +
                    (ruta.letraTransporte.ifEmpty { L.t("No especificada", "Not specified") }),
                style = BodySm, color = OnSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { seleccionada = null }) {
                Text(L.t("Elegir otra línea", "Choose another line"), style = BodySmMedium, color = AppPrimary)
            }
            Spacer(Modifier.height(14.dp))

            Text(L.t("¿DÓNDE SUBISTE? (OPCIONAL)", "WHERE DID YOU BOARD? (OPTIONAL)"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { mostrarMapaSubida = true },
                enabled = !esperandoUbicacion,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Map, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (puntoSubida == null) L.t("Marcar en el mapa", "Mark on the map")
                        else L.t("Ver o cambiar el punto", "View or change point"),
                        style = BodyMdMedium, color = AppPrimary
                    )
                    origenPunto?.let { origen ->
                        Text(if (origen == OrigenPuntoAutomatico.UBICACION_ACTUAL) L.t("Tu ubicación actual", "Your current location")
                            else L.t("Paradero de tu viaje", "Your trip's stop"), style = BodyXs, color = OnSurfaceVariant)
                    }
                }
            }
            if (puntoSubida != null) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = AppPrimary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(L.t("Punto seleccionado", "Point selected"), style = BodyXs, color = AppPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        tareaDireccion?.cancel()
                        puntoSubida = null
                        lugarSubida = ""
                        origenPunto = null
                        puntoQuitado = true
                    }) {
                        Text(L.t("Quitar", "Remove"), style = BodyXs, color = AppError)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = lugarSubida,
                onValueChange = { lugarSubida = it.take(120) },
                placeholder = { Text(L.t("Calle o referencia", "Street or landmark"), style = BodyMd) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SurfaceContainerLow,
                    unfocusedContainerColor = SurfaceContainerLow,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                textStyle = BodyMd.copy(color = OnSurface)
            )
            Text(
                // Nunca promete la ubicación actual si ya quedó descartada por estar
                // lejos de la línea.
                if (origenPunto == OrigenPuntoAutomatico.PARADERO_DEL_VIAJE) L.t(
                    "Marcamos el paradero de tu viaje. Si subiste en otro lugar, cámbialo en el mapa. Se guarda solo en tu teléfono.",
                    "We marked your trip's stop. If you boarded somewhere else, change it on the map. It's saved only on your phone."
                ) else if (necesitaPuntoAutomatico && distanciaUbicacionALinea != null) L.f(
                    "Estás a {0} de esta línea, así que no marcamos tu ubicación. Marca en el mapa dónde subiste.",
                    "You're {0} from this line, so we didn't mark your location. Mark on the map where you boarded.",
                    distanciaLegible(distanciaUbicacionALinea!!)
                ) else if (origenPunto == OrigenPuntoAutomatico.UBICACION_ACTUAL || (necesitaPuntoAutomatico && UbicacionPuntual.precisaConcedida(contexto))) L.t(
                    "Si no marcas otro lugar, tu ubicación actual queda como punto de subida. Se guarda solo en tu teléfono.",
                    "If you don't mark another place, your current location becomes your boarding point. It's saved only on your phone."
                ) else L.t(
                    "Marca el lugar y la dirección se escribe sola; puedes corregirla. Es opcional y se guarda solo en tu teléfono.",
                    "Mark the spot and the address is written for you; you can edit it. This is optional and stays on your phone."
                ),
                style = BodyXs, color = OnSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(Modifier.height(14.dp))

            Text(L.t("¿QUÉ TAN LLENO VA? (OPCIONAL)", "HOW FULL IS IT? (OPTIONAL)"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val opciones: List<Pair<String, Pair<String, ImageVector>>> = listOf(
                "" to (L.t("Prefiero no indicar", "Skip for now") to Icons.Filled.RemoveCircle),
                "empty" to (L.t("Vacío", "Empty") to Icons.Filled.Person),
                "space" to (L.t("Con espacio", "Room available") to Icons.Filled.People),
                "full" to (L.t("Lleno", "Full") to Icons.Filled.Groups)
            )
            opciones.forEach { (valor, par) ->
                val (titulo, icono) = par
                val activo = ocupacionElegida == valor
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { ocupacionElegida = valor }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(icono, null, tint = if (activo) AppPrimary else OnSurfaceVariant, modifier = Modifier.size(22.dp))
                    Text(titulo, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                    Icon(
                        if (activo) Icons.Filled.CheckCircle else Icons.Filled.RemoveCircle,
                        null,
                        tint = if (activo) AppPrimary else OnSurfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                L.t(
                    "Elige cómo va ahora. Puedes actualizarlo durante el viaje; el reporte vence en 3 minutos y necesita corroboración.",
                    "Choose how full it is now. You can update it during the trip; the report expires in 3 minutes and needs corroboration."
                ),
                style = BodyXs, color = OnSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(Modifier.height(18.dp))

            Button(
                onClick = { comenzarViaje(ruta) },
                enabled = consentimiento && configurado && !esperandoUbicacion,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)
            ) {
                if (esperandoUbicacion) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(L.t("Buscando tu ubicación…", "Finding your location…"), style = HeadlineXs, color = Color.White)
                } else {
                    Icon(Icons.Filled.DirectionsBus, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(L.t("Comenzar a ayudar", "Start helping"), style = HeadlineXs, color = Color.White)
                }
            }
        }
    }

    //----Mapa del punto de subida----
    if (mostrarMapaSubida && seleccionada != null) {
        MapaPuntoSubida(
            ruta = seleccionada!!,
            puntoInicial = puntoSubida,
            onConfirmar = { nuevo ->
                puntoSubida = nuevo
                origenPunto = null
                mostrarMapaSubida = false
                escribirDireccion(nuevo)
            },
            onCerrar = { mostrarMapaSubida = false }
        )
    }

    //----Consentimiento (mismo texto que el toggle de Ajustes)----
    if (mostrarConsentimiento) {
        DialogoConsentimientoContribucion(
            onAceptar = { mostrarConsentimiento = false },
            onCancelar = { mostrarConsentimiento = false }
        )
    }
}

/// Dialogo de consentimiento + permisos, compartido con el drawer de Ajustes
/// (TextoConsentimientoContribucion.confirmacion del iOS).
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun DialogoConsentimientoContribucion(onAceptar: () -> Unit, onCancelar: () -> Unit) {
    val contexto = LocalContext.current
    var ubicacionDenegada by remember { mutableStateOf(false) }
    // Permisos juntos (ubicacion + actividad fisica): la baliza necesita la
    // ubicacion; la actividad degrada a "unknown", no bloquea.
    val lanzadorPermisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val ubicacion = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        PassiveTrackingCoordinator.setContribucionActivada(ubicacion)
        if (!ubicacion) ubicacionDenegada = true
        else {
            val aviso = when {
                permisos[Manifest.permission.ACCESS_FINE_LOCATION] != true -> L.t("La ubicación aproximada puede impedir detectar tu viaje. Puedes dar acceso preciso en Ajustes.", "Approximate location may prevent trip detection. You can allow precise location in Settings.")
                android.os.Build.VERSION.SDK_INT >= 29 && permisos[Manifest.permission.ACTIVITY_RECOGNITION] != true -> L.t("Sin permiso de actividad física, la detección del viaje puede ser limitada.", "Without physical activity permission, trip detection may be limited.")
                else -> null
            }
            aviso?.let { android.widget.Toast.makeText(contexto, it, android.widget.Toast.LENGTH_LONG).show() }
            onAceptar()
        }
    }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(L.t("Ayudar con ubicaciones en tiempo real", "Help with real-time locations")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
            if (ubicacionDenegada) {
                Text(L.t("No se activaron los aportes porque falta permiso de ubicación. Puedes revisarlo en Ajustes.", "Contributions were not enabled because location permission is missing. You can review it in Settings."), color = AppError)
                TextButton(onClick = { contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${contexto.packageName}"))) }) { Text(L.t("Abrir Ajustes", "Open Settings")) }
            }
            Text(
                L.t(
                    "Solo tras confirmar un viaje se enviarán ubicación, fecha, ruta y datos de movimiento al servicio configurado, asociados a la cuenta de esta instalación y al identificador del viaje. La cuenta permite relacionar distintos viajes. El servidor puede conservar un historial sin borrado automático, según su configuración. Por defecto, el envío se pausa en segundo plano o con la pantalla bloqueada; puedes permitir que continúe durante tus viajes. Desactivar detiene futuros envíos; no borra lo recibido.",
                    "Only after confirming a trip will location, time, route and motion data be sent to the configured service, linked to this installation's account and the trip identifier. The account allows different trips to be linked. Depending on its configuration, the server may keep a history without automatic deletion. By default, uploads pause in the background or while the screen is locked; you can allow them to continue during your trips. Turning this off stops future uploads; it does not delete data already received."
                ),
                style = BodySm
            )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                lanzadorPermisos.launch(arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ))
            }) {
                Text(L.t("Aceptar y activar", "Accept and turn on"))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel")) }
        }
    )
}

@Composable
internal fun SelectorSegundoPlano() {
    val activo by PassiveTrackingCoordinator.segundoPlanoPermitido.collectAsState()
    var confirmar by remember { mutableStateOf(false) }
    val contexto = LocalContext.current
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        PassiveTrackingCoordinator.establecerSegundoPlano(concedido)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(L.t("Seguir en segundo plano", "Continue in background"), style = BodyMdMedium, color = OnSurface)
            Text(if (activo) L.t("También en segundo plano durante viajes", "Also in the background during trips")
            else L.t("Solo con la app abierta", "Only while the app is open"), style = BodyXs, color = OnSurfaceVariant)
        }
        Switch(checked = activo, onCheckedChange = {
            if (it) confirmar = true else PassiveTrackingCoordinator.establecerSegundoPlano(false)
        })
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false },
        title = { Text(L.t("¿Seguir ayudando en segundo plano?", "Keep helping in the background?")) },
        text = { Text(L.t("Durante un viaje, RutaUTP seguirá usando tu ubicación y enviando los mismos datos aunque bloquees la pantalla o cambies de app. Android mostrará una notificación mientras siga activo. Se detiene al terminar el viaje y consume más batería. Puedes desactivarlo cuando quieras.",
            "During a trip, RutaUTP will keep using your location and sending the same data even if you lock the screen or switch apps. Android shows a notification while active. It stops at the end of the trip and uses more battery. You can turn it off at any time.")) },
        confirmButton = { TextButton(onClick = {
            confirmar = false
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                androidx.core.content.ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else PassiveTrackingCoordinator.establecerSegundoPlano(androidx.core.app.NotificationManagerCompat.from(contexto).areNotificationsEnabled())
        }) { Text(L.t("Permitir en segundo plano", "Allow in background")) } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text(L.t("Cancelar", "Cancel")) } }
    )
}

/// De dónde salió un punto de subida que la persona no eligió en el mapa.
internal enum class OrigenPuntoAutomatico { UBICACION_ACTUAL, PARADERO_DEL_VIAJE }

internal const val DISTANCIA_MAXIMA_SUBIDA_M = 200.0

/// Distancia del punto a la línea; null si no se puede proyectar.
internal fun distanciaALinea(punto: LatLng, ruta: RutaGTFS): Double? =
    com.example.rutautpnative.data.geo.PolylineMatching.proyectarEnShape(punto, ruta.shape)?.distanciaM

/// Un punto describe una subida solo a 200 m o menos de la línea, la misma
/// regla del mapa de subida (distanciaExcesiva de BoardingPointMap iOS).
internal fun puntoJuntoALinea(punto: LatLng, ruta: RutaGTFS): Boolean =
    distanciaALinea(punto, ruta)?.let { it <= DISTANCIA_MAXIMA_SUBIDA_M } == true

/// Distancia a la línea en el idioma activo: metros o kilómetros con un decimal.
internal fun distanciaLegible(metros: Double): String {
    val formato = java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag(L.codigo))
    return if (metros < 1000) "${kotlin.math.round(metros).toInt()} m"
    else formato.apply { maximumFractionDigits = 1; minimumFractionDigits = 0 }.format(metros / 1000) + " km"
}

/// Mapa del punto de subida (BoardingPointMap iOS): shape de la linea, tocar
/// para colocar el punto, "marcar mi ubicacion actual" y "Usar este punto".
/// Solo «Usar este punto» confirma donde subio; la ubicacion actual solo propone.
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MapaPuntoSubida(
    ruta: RutaGTFS,
    puntoInicial: PuntoSubida?,
    onConfirmar: (PuntoSubida) -> Unit,
    onCerrar: () -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val permisoUbicacion = rememberPermissionState(Manifest.permission.ACCESS_FINE_LOCATION)

    val centroInicial = puntoInicial?.let { LatLng(it.latitude, it.longitude) }
    val camara = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(centroInicial ?: GTFSRepository.coordenadaUTP, 16f)
    }
    var punto by remember { mutableStateOf(puntoInicial) }
    var buscandoUbicacion by remember { mutableStateOf(true) }
    var mensajeUbicacion by remember { mutableStateOf<String?>(null) }
    var mostrarAjustes by remember { mutableStateOf(false) }
    var peticionUbicacion by remember { mutableStateOf(0) }
    var revisionPunto by remember { mutableIntStateOf(0) }

    fun pedirUbicacion(reemplazar: Boolean) {
        buscandoUbicacion = true
        mensajeUbicacion = null
        mostrarAjustes = false
        val solicitud = peticionUbicacion
        UbicacionUnaVez.solicitar(contexto, scope) { resultado ->
            if (solicitud != peticionUbicacion) return@solicitar
            buscandoUbicacion = false
            val coordenada = resultado ?: run {
                when {
                    !permisoUbicacion.status.isGranted -> {
                        mostrarAjustes = true
                        mensajeUbicacion = L.t(
                            "La ubicación está desactivada para esta app. Actívala en Ajustes o marca el lugar manualmente.",
                            "Location is turned off for this app. Enable it in Settings or mark the spot manually."
                        )
                    }
                    else -> mensajeUbicacion = L.t(
                        "No pudimos obtener una ubicación reciente y precisa. Vuelve a intentarlo o marca el lugar manualmente.",
                        "Couldn't get a recent, accurate location. Try again or mark the spot manually."
                    )
                }
                null
            }
            if (coordenada != null && (punto == null || reemplazar)) {
                punto = PuntoSubida(coordenada.latitude, coordenada.longitude)
                scope.launch { camara.animarCamara(CameraUpdateFactory.newLatLngZoom(coordenada, 16f)) }
            }
        }
    }

    // Al abrir: proponer la ubicacion actual como punto (solo si no habia).
    LaunchedEffect(Unit) {
        if (permisoUbicacion.status.isGranted) {
            val solicitud = ++peticionUbicacion
            val revisionAlAbrir = revisionPunto
            UbicacionUnaVez.solicitar(contexto, scope) { resultado ->
                if (solicitud != peticionUbicacion) return@solicitar
                buscandoUbicacion = false
                if (resultado != null && revisionPunto == revisionAlAbrir) {
                    if (punto == null) punto = PuntoSubida(resultado.latitude, resultado.longitude)
                    scope.launch { camara.animarCamara(CameraUpdateFactory.newLatLngZoom(resultado, 16f)) }
                }
            }
        } else {
            buscandoUbicacion = false
        }
    }

    fun encuadrarRecorrido() {
        if (ruta.shape.size < 2) return
        scope.launch {
            val builder = LatLngBounds.builder()
            ruta.shape.forEach(builder::include)
            camara.animarCamara(CameraUpdateFactory.newLatLngBounds(builder.build(), 96))
        }
    }

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().ordenAccesiblePantalla().background(AppSurface)) {
            GoogleMap(
                modifier = Modifier.fillMaxSize().mapaDespuesDeControles(),
                cameraPositionState = camara,
                uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false),
                onMapClick = { coordenada ->
                    revisionPunto++
                    punto = PuntoSubida(coordenada.latitude, coordenada.longitude)
                }
            ) {
                TemaMapa()
                Polyline(points = ruta.shape, color = ruta.color, width = 10f)
                punto?.let { p ->
                    MarkerComposable(
                        state = MarkerState(LatLng(p.latitude, p.longitude)),
                        title = L.t("Aquí subí", "I boarded here")
                    ) {
                        Icon(Icons.Filled.Place, null, tint = AppPrimary, modifier = Modifier.size(40.dp))
                    }
                }
            }

            //----Barra superior----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(AppSurface)
                        .clickable(onClick = onCerrar),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, L.t("Cerrar", "Close"), tint = OnSurface, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    L.t("¿Dónde subiste?", "Where did you board?"),
                    style = BodyMdMedium, color = OnSurface,
                    modifier = Modifier
                        .shadow(2.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(AppSurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
                Spacer(Modifier.weight(1f))
                // "Ver el recorrido": encuadra el shape completo.
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(AppSurface)
                        .clickable { encuadrarRecorrido() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Map, L.t("Ver el recorrido", "Show route"), tint = OnSurface, modifier = Modifier.size(20.dp))
                }
            }

            //----Controles flotantes: mi ubicacion----
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 70.dp, end = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(AppPrimary)
                        .clickable {
                            if (permisoUbicacion.status.isGranted) {
                                peticionUbicacion++
                                pedirUbicacion(reemplazar = true)
                            } else {
                                permisoUbicacion.launchPermissionRequest()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (buscandoUbicacion) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Filled.MyLocation, L.t("Marcar mi ubicación actual", "Mark my current location"), tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }

            //----Panel inferior: mensaje + confirmacion----
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(AppSurface)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                mensajeUbicacion?.let { mensaje ->
                    Text(mensaje, style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                }
                if (mostrarAjustes) {
                    TextButton(onClick = {
                        contexto.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }) {
                        Text(L.t("Abrir Ajustes de ubicación", "Open location settings"))
                    }
                }
                Text(
                    L.t(
                        "Revisa el punto donde subiste antes de confirmarlo. La flecha marca tu ubicación actual; toca el mapa para elegir otro lugar.",
                        "Review where you boarded before confirming. The arrow marks your current location; tap the map to choose another spot."
                    ),
                    style = BodyXs, color = OnSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                val cercaDeRuta = punto?.let { p -> puntoJuntoALinea(LatLng(p.latitude, p.longitude), ruta) } == true
                if (punto != null && !cercaDeRuta) Text(L.t("El punto debe estar a menos de 200 m del recorrido.", "The point must be within 200 m of the route."), color = AppError, style = BodyXs)
                Button(
                    onClick = {
                        val p = punto ?: return@Button
                        onConfirmar(p)
                    },
                    enabled = cercaDeRuta && !buscandoUbicacion,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)
                ) {
                    Text(L.t("Usar este punto", "Use this point"), style = HeadlineXs, color = Color.White)
                }
            }
        }
    }
}

/// Aviso "Viaje iniciado" con cuenta atras de 6 s (AvisoViajeIniciado iOS):
/// se desliza hacia arriba o lateral para cerrarlo; no se repite al volver
/// al mapa durante un viaje existente. Con TalkBack no se cierra solo: se
/// oculta con la acción «Ocultar aviso».
@Composable
fun AvisoViajeIniciado(
    destino: String?,
    viajeIniciadoEn: Double,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val duracionS = 6.0
    val lector = remember { com.example.rutautpnative.ui.components.AppHaptics.lectorDePantallaActivo() }
    var segundosRestantes by remember { mutableIntStateOf(6) }
    var progreso by remember { mutableFloatStateOf(1f) }
    var desplazamientoY by remember { mutableFloatStateOf(0f) }
    var desplazamientoX by remember { mutableFloatStateOf(0f) }
    val progresoAnimado by animateFloatAsState(progreso, tween(300), label = "avisoViaje")

    LaunchedEffect(viajeIniciadoEn, lector) {
        if (lector) return@LaunchedEffect
        val cierre = viajeIniciadoEn + duracionS
        while (true) {
            val restante = cierre - System.currentTimeMillis() / 1000.0
            if (restante <= 0) { onCerrar(); break }
            segundosRestantes = ceil(restante).toInt()
            progreso = (restante / duracionS).toFloat()
            delay(((restante * 1000).coerceAtMost(1000.0)).toLong().coerceAtLeast(50L))
        }
    }

    val titulo = destino?.let { L.t("Hacia ", "To ") + it } ?: L.t("Viaje iniciado", "Trip started")
    val forma = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .offset { androidx.compose.ui.unit.IntOffset(desplazamientoX.toInt(), desplazamientoY.toInt()) }
            .shadow(4.dp, forma)
            .clip(forma)
            .background(AppSurface)
            .border(0.5.dp, OutlineVariant.copy(alpha = .3f), forma)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        if (desplazamientoY < -40f || abs(desplazamientoX) > 60f) onCerrar()
                        desplazamientoX = 0f; desplazamientoY = 0f
                    },
                    onDragCancel = { desplazamientoX = 0f; desplazamientoY = 0f }
                ) { change, amount ->
                    change.consume()
                    desplazamientoX += amount.x
                    desplazamientoY = (desplazamientoY + amount.y).coerceAtMost(0f)
                }
            }
            .clearAndSetSemantics {
                contentDescription = titulo + L.t(". Viaje iniciado.", ". Trip started.")
                stateDescription = L.t("Usa la acción Ocultar aviso para ver tu transporte público.",
                    "Use the Hide notice action to see your public transport.")
                customActions = listOf(CustomAccessibilityAction(L.t("Ocultar aviso", "Hide notice")) { onCerrar(); true })
            }
            .padding(14.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, style = BodySmMedium.copy(fontWeight = FontWeight.SemiBold), color = OnSurface)
            Text(
                if (lector) L.t("Desliza para ver tu transporte", "Swipe to see your transport")
                else L.t("Viaje iniciado · Se ocultará", "Trip started · Closing soon"),
                style = BodyXs, color = OnSurfaceVariant
            )
        }
        if (!lector) Box(contentAlignment = Alignment.Center, modifier = Modifier.size(30.dp)) {
            CircularProgressIndicator(
                progress = { progresoAnimado },
                modifier = Modifier.size(30.dp),
                strokeWidth = 3.dp,
                color = AppPrimary,
                trackColor = OutlineVariant.copy(alpha = 0.5f)
            )
            Text("$segundosRestantes", style = BodyXsMedium, color = OnSurface)
        }
    }
}

/// Código de la línea sin la letra (GTFSNombreParser.identificacionTransporte de iOS).
private fun codigoLinea(ruta: GeometriaRutaDeteccion): String =
    if (ruta.variante.isBlank() && ruta.linea.startsWith("CT-")) ruta.linea.substringBefore(' ') else ruta.linea

/// La letra del transporte sobre el color de la marca, como en iOS: pequeña
/// en la tarjeta del viaje y grande en sus detalles.
@Composable
private fun DistintivoLetra(letra: String, destacado: Boolean) {
    Column(
        Modifier
            .widthIn(min = if (destacado) 76.dp else 44.dp)
            .heightIn(min = if (destacado) 76.dp else 44.dp)
            .clip(RoundedCornerShape(if (destacado) 20.dp else 12.dp))
            .background(PrimaryFill)
            .padding(if (destacado) 12.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (destacado && letra.isNotEmpty()) Text(L.t("LETRA", "LETTER"), style = LabelCapsSm, color = OnPrimaryFill)
        if (letra.isEmpty()) Icon(Icons.Filled.DirectionsBus, null, tint = OnPrimaryFill,
            modifier = Modifier.size(if (destacado) 34.dp else 22.dp))
        else Text(letra, style = (if (destacado) HeadlineLg else HeadlineSm), color = OnPrimaryFill)
    }
}

/// Tarjeta del viaje activo (TripContributionPanel iOS): abre los detalles
/// con la ocupacion, el estado y las opciones del viaje.
@Composable
fun TarjetaContribucionViaje(onAbrirDetalles: () -> Unit, modifier: Modifier = Modifier) {
    val ruta by PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    val r = ruta ?: return
    val forma = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, forma)
            .clip(forma)
            .background(AppSurface)
            .border(0.5.dp, OutlineVariant.copy(alpha = .3f), forma)
            .clickable {
                com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                onAbrirDetalles()
            }
            .clearAndSetSemantics {
                contentDescription = L.t("Tu transporte público. Línea ", "Your public transport. Line ") + r.lineaConLetra
                stateDescription = L.t("Abre la ocupación y las opciones para cambiar de línea o finalizar el viaje.",
                    "Opens occupancy and options to change line or end the trip.")
                role = Role.Button
                onClick { onAbrirDetalles(); true }
            }
            .padding(12.dp)
    ) {
        DistintivoLetra(r.letraTransporte, destacado = false)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(L.t("Tu transporte público", "Your public transport"), style = BodyXs, color = OnSurfaceVariant)
            Text(L.t("Línea ", "Line ") + codigoLinea(r), style = BodySmMedium.copy(fontWeight = FontWeight.SemiBold), color = OnSurface)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/// Detalles del viaje activo (tripDetails iOS): linea y letra, lugar de
/// subida, ocupacion del micro, estado del publicador, cambio de linea o
/// transbordo y "Finalizar viaje" con su confirmación dentro de la hoja.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaDetallesViaje(onCerrar: () -> Unit, itinerario: com.example.rutautpnative.data.routing.TransitPlanner.Plan? = null) {
    var cambiandoLinea by remember { mutableStateOf(false) }
    val ruta by PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    // El segundo micro del itinerario, si el viaje va en el primero.
    val siguienteTramo = itinerario?.takeIf { ruta?.routeId == it.ruta.id }?.transbordo?.ruta

    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBackground
    ) {
        if (cambiandoLinea) {
            ContenidoSeleccionViaje(
                rutaSugeridaID = siguienteTramo?.id,
                itinerario = itinerario,
                onComenzar = onCerrar,
                onCancelar = { cambiandoLinea = false }
            )
        } else {
            DetallesViajeContenido(
                itinerario = itinerario,
                siguienteTramo = siguienteTramo,
                onCerrar = onCerrar,
                onCambiarLinea = {
                    com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                    cambiandoLinea = true
                }
            )
        }
    }
}

@Composable
private fun DetallesViajeContenido(
    itinerario: com.example.rutautpnative.data.routing.TransitPlanner.Plan?,
    siguienteTramo: RutaGTFS?,
    onCerrar: () -> Unit,
    onCambiarLinea: () -> Unit
) {
    val ruta by PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    val lineaConfirmada by PassiveTrackingCoordinator.lineaConfirmada.collectAsState()
    val lugarSubida by PassiveTrackingCoordinator.lugarSubida.collectAsState()
    val puntoSubida by PassiveTrackingCoordinator.puntoSubida.collectAsState()
    val mensaje by PassiveTrackingCoordinator.mensajeEstado.collectAsState()
    val estadoPublicador by PassiveTrackingCoordinator.estadoPublicador.collectAsState()
    val consentimiento by PassiveTrackingCoordinator.consentimiento.collectAsState()
    val ejecutando by PassiveTrackingCoordinator.ejecutando.collectAsState()
    var confirmandoFin by remember { mutableStateOf(false) }

    val r = ruta ?: return
    val empresa = itinerario?.let { listOfNotNull(it.ruta, it.transbordo?.ruta) }
        ?.firstOrNull { it.id == r.routeId }?.empresa?.takeIf { it.isNotBlank() }

    // Ocupacion del viaje: el servicio vive con la sesion de observacion.
    val servicio = remember { PassiveTrackingCoordinator.ocupacionViaje }
    val enviando by (servicio?.enviando ?: remember { MutableStateFlow(false) }).collectAsState()
    val resultado by (servicio?.resultado ?: remember { MutableStateFlow<String?>(null) }).collectAsState()
    val elegida by (servicio?.seleccionViaje ?: remember { MutableStateFlow<EstadoOcupacion?>(null) }).collectAsState()

    val colorEstado = when (estadoPublicador) {
        MQTTObservationPublisher.EstadoPublicador.INACTIVO -> OnSurfaceVariant
        MQTTObservationPublisher.EstadoPublicador.CONECTANDO -> NaranjaAdvertencia
        MQTTObservationPublisher.EstadoPublicador.CONECTADO -> VerdeExito
        MQTTObservationPublisher.EstadoPublicador.FALLO -> AppError
    }

    Column(Modifier.fillMaxWidth()) {
        // Barra de la hoja: título al centro y «Listo» a la derecha, como en iOS.
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text(L.t("Tu viaje", "Your trip"), style = HeadlineBody, color = OnSurface,
                modifier = Modifier.align(Alignment.Center).semantics { heading() })
            TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text(L.t("Listo", "Done"), style = BodyMdMedium, color = AcentoInterfaz)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SeccionViaje(null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 8.dp).clearAndSetSemantics {
                        contentDescription = L.t("Tu transporte público. Línea ", "Your public transport. Line ") +
                            r.lineaConLetra + (empresa?.let { ". $it" } ?: "")
                        heading()
                    }
                ) {
                    DistintivoLetra(r.letraTransporte, destacado = true)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(L.t("Tu transporte público", "Your public transport"), style = BodyXs, color = OnSurfaceVariant)
                        Text(L.t("Línea ", "Line ") + codigoLinea(r), style = HeadlineSm, color = OnSurface)
                        empresa?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
                    }
                }
                lugarSubida?.let { lugar -> FilaIconoViaje(Icons.Filled.Place, L.t("Subiste en: ", "Boarded at: ") + lugar, OnSurface) }
                if (puntoSubida != null) FilaIconoViaje(Icons.Filled.CheckCircle,
                    L.t("Punto de subida guardado", "Boarding point saved"), OnSurfaceVariant)
            }

            SeccionViaje(L.t("Ocupación del micro", "Bus occupancy")) {
                Text(L.t("¿Qué tan lleno va ahora?", "How full is it now?"), style = BodySm, color = OnSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(EstadoOcupacion.VACIO, EstadoOcupacion.CON_ESPACIO, EstadoOcupacion.LLENO).forEach { estado ->
                        OpcionOcupacionViaje(estado, elegida == estado, !enviando, Modifier.weight(1f)) {
                            com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                            PassiveTrackingCoordinator.actualizarOcupacionViaje(estado)
                        }
                    }
                }
                resultado?.let { Text(it, style = BodyXs, color = OnSurfaceVariant) }
                Text(L.t("Puedes actualizarlo durante el viaje. El reporte vence en 3 minutos y necesita corroboración.",
                    "You can update it during your trip. The report expires in 3 minutes and needs corroboration."),
                    style = BodyXs, color = OnSurfaceVariant)
            }

            SeccionViaje(L.t("Estado del viaje", "Trip status")) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(if (lineaConfirmada != null) Icons.Filled.CheckCircle else Icons.Filled.GraphicEq, null,
                        tint = colorEstado, modifier = Modifier.size(20.dp))
                    Text(
                        if (lineaConfirmada != null) L.t("Estás ayudando en esta línea.", "You're helping on this line.")
                        else L.t("Esperando detectar movimiento compatible con tu línea.", "Waiting for movement matching your line."),
                        style = BodySmMedium, color = OnSurface, modifier = Modifier.weight(1f)
                    )
                }
                if (mensaje.isNotBlank()) Text(mensaje, style = BodyXs, color = OnSurfaceVariant)
                if (consentimiento && !ejecutando) {
                    TextButton(onClick = { PassiveTrackingCoordinator.setContribucionActivada(true) }) {
                        Text(L.t("Reintentar detección", "Retry detection"), style = BodySmMedium, color = AcentoInterfaz)
                    }
                }
            }

            // Sin itinerario se puede cambiar de línea; con uno, solo tomar su transbordo.
            if (siguienteTramo != null || itinerario == null) SeccionViaje(null) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onCambiarLinea),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (siguienteTramo != null) Icon(Icons.Filled.CallSplit, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                    Text(
                        siguienteTramo?.let { L.t("Tomar transbordo", "Take the transfer") + " · " + it.lineaConLetra }
                            ?: L.t("Cambiar de línea", "Change line"),
                        style = BodyMd, color = AcentoInterfaz
                    )
                }
            }
        }

        // «Finalizar viaje» fijo al pie; la confirmación vive dentro de la hoja.
        HorizontalDivider(color = OutlineVariant.copy(alpha = .5f))
        val tintaError = if (AppError.luminance() > .5f) Color(0xFF3B0007) else Color.White
        Column(
            Modifier.fillMaxWidth().background(AppSurface).padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (confirmandoFin) {
                Text(L.t("¿Finalizar este viaje?", "End this trip?"), style = HeadlineBody, color = OnSurface,
                    modifier = Modifier.semantics { heading() })
                Text(L.t("Se dejará de compartir la ubicación de este micro y volverás al mapa principal.",
                    "Sharing this bus's location will stop and you'll return to the main map."), style = BodyXs, color = OnSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonPieViaje(L.t("Cancelar", "Cancel"), SurfaceContainerLow, OnSurface, 48.dp, Modifier.weight(1f)) {
                        confirmandoFin = false
                    }
                    BotonPieViaje(L.t("Finalizar viaje", "End trip"), AppError, tintaError, 48.dp, Modifier.weight(1f)) {
                        com.example.rutautpnative.ui.components.AppHaptics.impacto()
                        PassiveTrackingCoordinator.terminarViajeDeclarado()
                        onCerrar()
                    }
                }
            } else {
                BotonPieViaje(L.t("Finalizar viaje", "End trip"), AppError, tintaError, 54.dp, Modifier.fillMaxWidth(),
                    icono = Icons.Filled.StopCircle) {
                    com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                    confirmandoFin = true
                }
            }
        }
    }
}

/// Sección agrupada de la hoja, como las del Form de iOS.
@Composable
private fun SeccionViaje(titulo: String?, contenido: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        titulo?.let {
            Text(it, style = HeadlineBody, color = OnSurface, modifier = Modifier.padding(start = 4.dp).semantics { heading() })
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AppSurface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenido
        )
    }
}

@Composable
private fun FilaIconoViaje(icono: ImageVector, texto: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { }) {
        Icon(icono, null, tint = if (color == OnSurface) AcentoInterfaz else color, modifier = Modifier.size(18.dp))
        Text(texto, style = BodySm, color = color, modifier = Modifier.weight(1f))
    }
}

/// Respuesta de ocupación con su icono y su tinta, marcada al elegirla.
@Composable
private fun OpcionOcupacionViaje(estado: EstadoOcupacion, elegida: Boolean, habilitada: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val oscuro = AppSurface.luminance() < .5f
    val (titulo, icono, tinta) = when (estado) {
        EstadoOcupacion.VACIO -> Triple(L.t("Vacío", "Empty"), Icons.Filled.Person, if (oscuro) Color(0xFF81DCA6) else Color(0xFF1F6F45))
        EstadoOcupacion.CON_ESPACIO -> Triple(L.t("Con espacio", "Room available"), Icons.Filled.People, if (oscuro) Color(0xFFFFC078) else Color(0xFF854A0E))
        EstadoOcupacion.LLENO -> Triple(L.t("Lleno", "Full"), Icons.Filled.Groups, if (oscuro) Color(0xFFFF9A9F) else Color(0xFFB42330))
    }
    val forma = RoundedCornerShape(16.dp)
    val color = if (elegida) tinta else OnSurfaceVariant
    Box(
        modifier
            .heightIn(min = 82.dp)
            .clip(forma)
            .background(if (elegida) tinta.copy(alpha = .12f) else SurfaceContainerLow)
            .border(1.dp, if (elegida) tinta.copy(alpha = .6f) else OutlineVariant.copy(alpha = .3f), forma)
            .clickable(enabled = habilitada, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = titulo
                selected = elegida
                role = Role.RadioButton
                if (habilitada) this.onClick { onClick(); true }
            }
            .padding(12.dp)
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icono, null, tint = color, modifier = Modifier.size(22.dp))
            Text(titulo, style = BodyXsMedium.copy(fontWeight = FontWeight.SemiBold), color = color, maxLines = 1)
        }
        if (elegida) Icon(Icons.Filled.CheckCircle, null, tint = tinta,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).size(12.dp))
    }
}

@Composable
private fun BotonPieViaje(texto: String, fondo: Color, tinta: Color, alto: androidx.compose.ui.unit.Dp, modifier: Modifier,
    icono: ImageVector? = null, onClick: () -> Unit) {
    val forma = RoundedCornerShape(if (alto > 50.dp) 16.dp else 14.dp)
    Row(
        modifier.heightIn(min = alto).clip(forma).background(fondo).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        icono?.let { Icon(it, null, tint = tinta, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(texto, style = HeadlineBody, color = tinta, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

