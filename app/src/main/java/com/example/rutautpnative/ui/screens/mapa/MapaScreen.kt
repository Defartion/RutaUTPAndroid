package com.example.rutautpnative.ui.screens.mapa

import com.google.maps.android.compose.MarkerState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.SedeTrabajoStore
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.model.SedeTrabajo
import com.example.rutautpnative.data.geo.Geocodificacion
import com.example.rutautpnative.data.routing.TransitPlanner
import com.example.rutautpnative.data.routing.CaminataDirecta
import com.example.rutautpnative.data.senias.SeniasOverlay
import com.example.rutautpnative.data.tracking.MQTTObservationPublisher
import com.example.rutautpnative.data.conexion.ConexionInstalacionStore
import com.example.rutautpnative.data.google.ServiciosGoogle
import com.example.rutautpnative.data.tracking.MQTTConfiguration
import com.example.rutautpnative.data.tracking.ProblemaFlota
import com.example.rutautpnative.data.tracking.OccupancyService
import com.example.rutautpnative.data.tracking.PassiveTrackingCoordinator
import com.example.rutautpnative.data.ubicacion.LocationService
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.model.TipoReporte
import com.example.rutautpnative.ui.components.BottomNavBar
import com.example.rutautpnative.ui.components.FocoAccesible
import com.example.rutautpnative.ui.components.mapaDespuesDeControles
import com.example.rutautpnative.ui.components.ordenAccesiblePantalla
import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import com.example.rutautpnative.ui.components.senableAccion
import com.example.rutautpnative.ui.components.iconoParaCategoria
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.MapaUbicacionPicker
import com.example.rutautpnative.ui.screens.RouteChangesSheet
import com.example.rutautpnative.ui.screens.agruparAvisos
import com.example.rutautpnative.ui.screens.MAXIMO_AVISOS_SIN_RUTA
import com.example.rutautpnative.ui.screens.etiquetaMotivo
import com.example.rutautpnative.ui.screens.iconoMotivo
import com.example.rutautpnative.ui.screens.colorMotivo
import com.example.rutautpnative.data.tracking.RouteChangesStore
import com.example.rutautpnative.data.routing.RecorridoVigente
import com.example.rutautpnative.ui.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PatternItem
import com.google.maps.android.compose.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.rutautpnative.ui.components.AlEstarVisible
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.max

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MapaScreen(router: AppRouter, vm: MapaViewModel = viewModel()) {
    val focusManager = LocalFocusManager.current
    val densidadPantalla = LocalDensity.current
    val altoPantalla = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    var altoBarraInferior by remember { mutableStateOf(100.dp) }
    var altoPanelInferior by remember { mutableStateOf(158.dp) }
    var mostrarDrawer by remember { mutableStateOf(false) }
    val mapaConfigurado = remember { ServiciosGoogle.mapaConfigurado }
    val focoMenu = remember { FocusRequester() }
    var restaurarFocoMenu by remember { mutableStateOf(false) }
    var showReportarSheet by remember { mutableStateOf(false) }
    var mostrarCambiosRuta by remember { mutableStateOf(false) }
    var mostrarLeyenda by remember { mutableStateOf(false) }
    var grupoAvisos by remember { mutableStateOf<Set<String>>(emptySet()) }
    val avisos by RouteChangesStore.alertas.collectAsState()
    // Sin ruta ni viaje se muestran hasta 100 avisos, el mismo máximo de
    // incidencias simuladas del backend (maximoCambiosSinRuta de iOS).
    val sinGuia = vm.itinerario == null && vm.caminataDirecta == null &&
        PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState().value == null
    val gruposAvisos = remember(avisos, sinGuia) { agruparAvisos(if (sinGuia) avisos.take(MAXIMO_AVISOS_SIN_RUTA) else avisos) }
    val catalogoAvisos by produceState(emptyMap<String, RutaGTFS>(), avisos.isNotEmpty(), TransporteApp.busesUTPActivos) {
        value = if (avisos.isNotEmpty()) GTFSRepository.rutas().associateBy { it.id } else emptyMap()
    }
    LaunchedEffect(avisos) { vm.actualizarAvisos(avisos) }

    // Android permite conceder solo la ubicación aproximada.
    val permisosUbicacion = rememberMultiplePermissionsState(
        listOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ),
        onPermissionsResult = { LocationService.refrescarEstadoAutorizacion() }
    )
    val autorizadoGPS = permisosUbicacion.permissions.any { it.status.isGranted }
    // El GPS determina el marcador personal. La flota tiene sus propias coordenadas.
    val ubicacionUsuario = vm.userRealCoordinate?.takeIf { autorizadoGPS }

    // Chips de destino: sede (si es la referencia) + fijos + lugares guardados
    // — el refrescarDestinos del iOS. Reaccionan a Guardado Y a la sede.
    val lugaresGuardados by LugaresStore.observar().collectAsState(initial = emptyList())
    LaunchedEffect(lugaresGuardados, vm.sedeTrabajo) {
        vm.destinos = chipsDesde(lugaresGuardados, vm.sedeTrabajo)
    }

    // Sede de trabajo / Buses UTP: al abrir y ante cualquier cambio de la
    // sede, la temática o el modo, refresca marcador, cámara y líneas.
    LaunchedEffect(SedeTrabajoStore.sede?.id, SedeTrabajoStore.utpComoReferencia, TransporteApp.busesUTPActivos) {
        vm.actualizarSedeTrabajo()
    }

    LaunchedEffect(router.cambioRutaPendiente, router.consultaCambiosPendiente) {
        if (router.cambioRutaPendiente != null || router.consultaCambiosPendiente) {
            grupoAvisos = emptySet()
            mostrarCambiosRuta = true
        }
    }
    // "Elegir en el mapa": picker a pantalla completa + geocodificación inversa.
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var mostrarAlternativas by remember { mutableStateOf(false) }
    var mostrarElegirDestino by remember { mutableStateOf(false) }

    //----Colocación de marcador estilo Uber (Fase 5)----
    // El punto se fija AUTOMÁTICAMENTE 1 s después de que la cámara deja de
    // moverse; con TalkBack activo el botón abre el picker accesible.
    var modoColocarMarcador by remember { mutableStateOf(false) }
    var confirmacionMarcador by remember { mutableStateOf<Job?>(null) }
    var marcadorUsuario by remember { mutableStateOf<LatLng?>(null) }

    fun cancelarPendienteMarcador() {
        confirmacionMarcador?.cancel()
        confirmacionMarcador = null
    }

    fun fijarMarcadorEnCentro() {
        cancelarPendienteMarcador()
        if (!modoColocarMarcador) return
        val centro = vm.cameraPositionState.position.target
        if (!centro.latitude.isFinite() || !centro.longitude.isFinite()) return
        com.example.rutautpnative.ui.components.AppHaptics.impacto(medio = true)
        marcadorUsuario = centro
        modoColocarMarcador = false
        // Misma entrada que buscador y destinos guardados: calcula caminata +
        // micro + caminata y actualiza las líneas cercanas.
        vm.seleccionarLugarExterno(
            titulo = L.t("Punto marcado", "Marked point"),
            lat = centro.latitude,
            lon = centro.longitude
        )
    }

    fun programarConfirmacionMarcador() {
        cancelarPendienteMarcador()
        if (!modoColocarMarcador) return
        val punto = vm.cameraPositionState.position.target
        if (!punto.latitude.isFinite() || !punto.longitude.isFinite()) return
        confirmacionMarcador = scope.launch {
            delay(1_000)
            if (modoColocarMarcador) fijarMarcadorEnCentro()
        }
    }

    fun cancelarMarcador() {
        cancelarPendienteMarcador()
        com.example.rutautpnative.ui.components.AppHaptics.impacto()
        modoColocarMarcador = false
    }

    /// Quita el pin colocado y devuelve los paneles; si el pin ES el destino
    /// actual, también limpia la ruta (despejarMarcador del iOS).
    fun despejarMarcador() {
        cancelarPendienteMarcador()
        com.example.rutautpnative.ui.components.AppHaptics.impacto()
        val pin = marcadorUsuario
        val destino = vm.destinoSeleccionado
        if (pin != null && destino != null &&
            pin.latitude == destino.lat && pin.longitude == destino.lon
        ) {
            vm.limpiar()
        }
        marcadorUsuario = null
    }

    // La cámara en movimiento cancela la confirmación pendiente; al frenar se
    // reprograma con el nuevo centro.
    LaunchedEffect(vm.cameraPositionState.isMoving) {
        if (modoColocarMarcador) {
            if (vm.cameraPositionState.isMoving) cancelarPendienteMarcador()
            else programarConfirmacionMarcador()
        }
    }
    // Cambiar o limpiar el destino retira el pin si ya no coincide (iOS idem).
    LaunchedEffect(vm.destinoSeleccionado?.id) {
        val pin = marcadorUsuario ?: return@LaunchedEffect
        val destino = vm.destinoSeleccionado ?: run { marcadorUsuario = null; return@LaunchedEffect }
        if (pin.latitude != destino.lat || pin.longitude != destino.lon) {
            marcadorUsuario = null
        }
    }

    //----Destinos guardados del drawer de búsqueda (Fase 5)----
    var mostrarDestinosGuardados by remember { mutableStateOf(false) }
    // Panel de cercanos colapsable: el estado vive en el ViewModel (sobrevive
    // al cambio de pestaña, igual que la flota, como el estado de pantalla de iOS).

    //----Flujo "¿Ya subiste? Confirma tu línea" (Fase 9)----
    // Puerto del bloque de recordatorio del MapaView.swift iOS: pregunta
    // automatica UNICA a los 30 s de fijar el itinerario, reintentada cada
    // 2 s mientras haya hojas abiertas/drawer/marcador, y reprogramable a
    // 120 s ("Recordarme en 2 minutos").
    var mostrarConfirmacionAbordo by remember { mutableStateOf(false) }
    var mostrarDetallesViaje by remember { mutableStateOf(false) }
    var mostrarBuscarDestino by remember { mutableStateOf(false) }
    var tareaPregunta by remember { mutableStateOf<Job?>(null) }
    var fechaRecordatorio by remember { mutableStateOf<Long?>(null) }   // epoch ms
    var planDelRecordatorio by remember { mutableStateOf<TransitPlanner.Plan?>(null) }

    val rutaViaje by PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    val viajeIniciadoEn by PassiveTrackingCoordinator.viajeIniciadoEn.collectAsState()
    val viajeActivo = rutaViaje != null
    // La barra de pestañas solo se ve sin destino, guía, viaje ni colocación
    // del marcador (mostrarNavegacionPrincipal de iOS): con una ruta el mapa
    // queda para la guía, Reportar y la ubicación.
    val navVisible = !viajeActivo && vm.destinoSeleccionado == null && !vm.mostrandoGuia && !modoColocarMarcador
    val espacioNav = if (navVisible) altoBarraInferior else 0.dp
    val detalleBusVisible = vm.busSeleccionado != null && !viajeActivo && !modoColocarMarcador
    LaunchedEffect(mostrarDrawer, detalleBusVisible, modoColocarMarcador, restaurarFocoMenu) {
        if (!mostrarDrawer && !detalleBusVisible && !modoColocarMarcador && restaurarFocoMenu) {
            FocoAccesible.mover(focoMenu)
            restaurarFocoMenu = false
        }
    }
    BackHandler(enabled = detalleBusVisible && !mostrarDrawer) { vm.seleccionarBus(null) }
    val corredorPromociones = remember(vm.itinerario, vm.caminataDirecta, rutaViaje, avisos) {
        // A pie, las ofertas siguen el camino: puede encontrarse algo al paso.
        vm.itinerario?.let(TransitPlanner::puntosCombinados) ?: rutaViaje?.shape ?: vm.caminataDirecta?.coordenadas.orEmpty()
    }
    val negociosRuta by produceState(emptyList<com.example.rutautpnative.model.Negocio>(), corredorPromociones) {
        value = com.example.rutautpnative.data.negocios.NegociosService.enRuta(corredorPromociones)
    }
    var consultarLocales by remember(corredorPromociones) { mutableStateOf(false) }
    val localesRuta by produceState(emptyList<com.example.rutautpnative.data.places.PlacesService.Sugerencia>(), corredorPromociones, consultarLocales) {
        value = if (consultarLocales) com.example.rutautpnative.data.places.PlacesService.localesEnRuta(corredorPromociones) else emptyList()
    }
    var localSeleccionado by remember { mutableStateOf<com.example.rutautpnative.data.places.PlacesService.Sugerencia?>(null) }
    var negocioSeleccionado by remember { mutableStateOf<com.example.rutautpnative.model.Negocio?>(null) }
    var avisoViajeVisible by remember { mutableStateOf(false) }
    /// Encuadre tras el que la persona tocó el botón de ubicación: el toque
    /// manda y no se repite después el acercamiento automático.
    var enfoqueCancelado by remember { mutableIntStateOf(-1) }

    fun cancelarPreguntaViaje() {
        tareaPregunta?.cancel()
        tareaPregunta = null
        fechaRecordatorio = null
        planDelRecordatorio = null
        mostrarConfirmacionAbordo = false
    }

    fun iniciarEsperaPregunta(retardoMinimoS: Long = 0) {
        tareaPregunta?.cancel()
        val fecha = fechaRecordatorio ?: return
        val plan = planDelRecordatorio
        val esperaMs = max(retardoMinimoS * 1000, fecha - System.currentTimeMillis())
        tareaPregunta = scope.launch {
            delay(esperaMs)
            while (isActive) {
                // El recordatorio pertenece a ESA ruta: cambiarla o quitarla,
                // recalcular o iniciar un viaje lo cancela (iOS idem).
                if (plan !== vm.itinerario || vm.itinerario == null || vm.calculandoItinerario ||
                    PassiveTrackingCoordinator.rutaViajeSeleccionada.value != null
                ) {
                    cancelarPreguntaViaje()
                    return@launch
                }
                // Mantener el recordatorio pendiente sin interrumpir otras hojas.
                val despejado = !showReportarSheet && !mostrarCambiosRuta && !mostrarElegirDestino &&
                    !mostrarDrawer && vm.busSeleccionado == null && !mostrarBuscarDestino
                if (despejado) {
                    fechaRecordatorio = null
                    mostrarConfirmacionAbordo = true
                    return@launch
                }
                delay(2_000)
            }
        }
    }

    fun programarPreguntaViaje(enSegundos: Long) {
        tareaPregunta?.cancel()
        val plan = vm.itinerario
        if (plan == null || PassiveTrackingCoordinator.rutaViajeSeleccionada.value != null) {
            fechaRecordatorio = null
            return
        }
        planDelRecordatorio = plan
        fechaRecordatorio = System.currentTimeMillis() + enSegundos * 1000
        iniciarEsperaPregunta()
    }

    // Pregunta automatica a los 30 s de fijar cada itinerario (iOS la ata al
    // itinerarioFocusTick); recalcular o limpiar la ruta la cancela.
    LaunchedEffect(vm.itinerario) {
        if (vm.itinerario != null) programarPreguntaViaje(30) else cancelarPreguntaViaje()
    }
    LaunchedEffect(vm.calculandoItinerario) {
        if (vm.calculandoItinerario) {
            tareaPregunta?.cancel()
            tareaPregunta = null
        }
    }
    LaunchedEffect(rutaViaje) {
        if (rutaViaje != null) {
            cancelarPreguntaViaje()
            vm.seleccionarBus(null)
            // No repetir el aviso al volver al mapa durante un viaje existente.
            avisoViajeVisible = System.currentTimeMillis() / 1000.0 - (viajeIniciadoEn ?: 0.0) < 6.0
        } else {
            avisoViajeVisible = false
        }
    }

    // Segundo plano: el recordatorio se pausa; al volver, si vencio mientras
    // la app no estaba activa, se da un momento (3 s) antes de preguntar.
    val cicloVida = LocalLifecycleOwner.current
    DisposableEffect(cicloVida) {
        val observador = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_STOP -> {
                    tareaPregunta?.cancel()
                    tareaPregunta = null
                }
                Lifecycle.Event.ON_START -> {
                    if (fechaRecordatorio != null) iniciarEsperaPregunta(3)
                }
                else -> {}
            }
        }
        cicloVida.lifecycle.addObserver(observador)
        onDispose { cicloVida.lifecycle.removeObserver(observador) }
    }

    AlEstarVisible(vm::reanudar, vm::pausarPantalla)

    // Tras ver el recorrido completo, la cámara se acerca sola a la persona y
    // a su caminata hasta el paradero de subida (iOS aa4462d): 1,3 s para leer
    // la tarjeta y un movimiento de 0,8 s. No interrumpe a quien movió el
    // mapa, tocó la flecha, abrió el menú u otra hoja o eligió otra ruta.
    val viajeActivoActual by rememberUpdatedState(viajeActivo)
    val altoPantallaActual by rememberUpdatedState(altoPantalla)
    val anchoPantalla = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
    LaunchedEffect(vm.enfoqueItinerarioTick) {
        val tick = vm.enfoqueItinerarioTick
        if (tick == 0) return@LaunchedEffect
        delay(1_300)
        val ocupado = enfoqueCancelado == tick || viajeActivoActual || vm.calculandoItinerario ||
            vm.itinerario == null || vm.userRealCoordinate == null ||
            vm.cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE ||
            !cicloVida.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            mostrarDrawer || modoColocarMarcador || mostrarBuscarDestino || mostrarLeyenda ||
            showReportarSheet || mostrarElegirDestino || mostrarAlternativas || mostrarCambiosRuta ||
            mostrarConfirmacionAbordo || mostrarDetallesViaje || mostrarDestinosGuardados ||
            vm.busSeleccionado != null || negocioSeleccionado != null || localSeleccionado != null
        if (ocupado) return@LaunchedEffect
        // La franja libre es la del contentPadding del mapa con guía a la vista.
        val alto = altoPantallaActual
        val libre = alto - minOf(150.dp, alto * .23f) - minOf(MARGEN_CONTROLES_GUIA, alto * .29f)
        vm.enfocarCaminataSubida(anchoPantalla, libre.value)
    }
    LaunchedEffect(autorizadoGPS) {
        if (autorizadoGPS && cicloVida.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) vm.iniciarGPS()
    }

    // Consumir un destino pendiente publicado por otra pestaña (p.ej. zonas de
    // referencia en Seguridad): se limpia y se selecciona como si el usuario lo
    // hubiera buscado manualmente. Convive con rutaPendiente (estado aparte).
    LaunchedEffect(router.destinoPendiente) {
        val pendiente = router.destinoPendiente ?: return@LaunchedEffect
        router.destinoPendiente = null
        vm.seleccionarLugarExterno(pendiente.titulo, pendiente.lat, pendiente.lon)
    }

    if (mostrarAlternativas) AlternativasRutaSheet(vm) { mostrarAlternativas = false }

    Box(modifier = Modifier.fillMaxSize().ordenAccesiblePantalla()) {
        // La recepción MQTT y las tarjetas funcionan incluso en compilaciones sin clave de Maps.
        if (mapaConfigurado) GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .mapaDespuesDeControles()
                .padding(top = with(LocalDensity.current) {
                    WindowInsets.statusBars.getTop(this).toDp()
                }),
            cameraPositionState = vm.cameraPositionState,
            contentPadding = if (vm.mostrandoGuia && !detalleBusVisible) PaddingValues(
                top = minOf(150.dp, altoPantalla * .23f), bottom = minOf(MARGEN_CONTROLES_GUIA, altoPantalla * .29f)) else PaddingValues(0.dp),
            onMapClick = {
                focusManager.clearFocus()
                vm.seleccionarBus(null)
            },
            properties = MapProperties(isMyLocationEnabled = false),
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false)
        ) {
            // Las líneas de una incidencia comparten la calle nueva y a menudo el
            // tramo: cada trazo se dibuja una sola vez (48f27d7 de iOS).
            val trazosAvisos = HashSet<Triple<String, Boolean, List<LatLng>>>()
            gruposAvisos.forEach { grupo ->
                val aviso = grupo.first()
                val motivo = aviso.motivo ?: return@forEach
                val ids = grupo.map { it.id }.toSet()
                val seleccionado = ids.any { it in vm.avisosDestacados }
                val alejado = vm.cameraPositionState.position.zoom < 13.5f && !seleccionado
                val abrir = {
                    grupoAvisos = ids
                    vm.destacarAvisos(ids)
                    mostrarCambiosRuta = true
                }
                grupo.forEach { a ->
                    val ruta = catalogoAvisos[a.routeId]
                    val tramo = ruta?.let { RecorridoVigente.tramo(a, it) }.orEmpty()
                    if (tramo.size >= 2 && trazosAvisos.add(Triple(motivo.name, true, tramo))) Polyline(points = tramo, color = colorMotivo(motivo),
                        width = if (seleccionado) 12f else 7f, pattern = listOf(Dash(14f), Gap(9f)),
                        clickable = true, onClick = { abrir() }, zIndex = 6f)
                    val nueva = a.calleNueva
                    if (nueva.size >= 2 && trazosAvisos.add(Triple(motivo.name, false, nueva))) Polyline(points = nueva, color = Color(0xFF075DB5),
                        width = if (seleccionado) 12f else 7f, clickable = true, onClick = { abrir() }, zIndex = 7f)
                }
                MarkerComposable(keys = arrayOf<Any>(aviso.id, seleccionado, grupo.size, alejado),
                    state = MarkerState(position = aviso.coordenada), title = etiquetaMotivo(motivo),
                    snippet = aviso.place, zIndex = 10f,
                    onClick = { abrir(); true }) {
                    Box(Modifier.size(if (alejado) 12.dp else if (seleccionado) 42.dp else 34.dp).clip(CircleShape).background(colorMotivo(motivo)),
                        contentAlignment = Alignment.Center) {
                        if (!alejado) Icon(iconoMotivo(motivo), etiquetaMotivo(motivo), tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (!detalleBusVisible && !modoColocarMarcador) negociosRuta.forEach { negocio ->
                val seleccionado = negocioSeleccionado?.id == negocio.id
                MarkerComposable(keys = arrayOf<Any>(negocio.id, seleccionado),
                    state = MarkerState(LatLng(negocio.latitud, negocio.longitud)), title = negocio.nombre,
                    onClick = { negocioSeleccionado = negocio; true }) {
                    com.example.rutautpnative.ui.screens.NegocioBubbleMarker(negocio, seleccionado)
                }
            }
            if (!detalleBusVisible && !modoColocarMarcador) localesRuta.forEach { local ->
                MarkerComposable(keys = arrayOf<Any>(local.nombre, local.lat, local.lon),
                    state = MarkerState(LatLng(local.lat, local.lon)), title = local.nombre,
                    onClick = { localSeleccionado = local; true }) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(AppSurface).border(1.dp, OutlineVariant, CircleShape),
                        contentAlignment = Alignment.Center) { Icon(Icons.Filled.Restaurant, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp)) }
                }
            }
            // Marcador de referencia: campus UTP (con punto rojo si el modo
            // Buses UTP está activo) o la sede de trabajo elegida.
            if (vm.utpComoReferencia) {
                MarkerComposable(
                    state = MarkerState(position = GTFSRepository.coordenadaUTP),
                    title = L.t("Campus UTP Trujillo", "UTP Trujillo campus")
                ) {
                    MarcadorUTP(busesUTP = TransporteApp.busesUTPActivos)
                }
            } else {
                vm.sedeTrabajo?.let { sede ->
                    MarkerComposable(
                        state = MarkerState(position = LatLng(sede.lat, sede.lon)),
                        anchor = Offset(0.5f, 1f),
                        title = sede.nombre
                    ) {
                        MarcadorSedeTrabajo(sede)
                    }
                }
            }

            // El punto GPS ya no es un marcador del mapa: se dibuja como capa
            // encima (MarcadorUsuarioProyectado, 1a3ada6 de iOS).

            // Durante un viaje activo se muestra solo el recorrido elegido.
            val visibles = if (!viajeActivo) {
                com.example.rutautpnative.data.tracking.MapVehiclePreferences.visibles(
                    vm.busesAnimados, vm.busSeleccionado?.id
                ) { it.id }
            } else emptyList()
            visibles.forEach { bus ->
                val seleccionado = vm.busSeleccionado?.id == bus.id
                MarkerComposable(
                    // IMPORTANTE (maps-compose): el contenido de un
                    // MarkerComposable se dibuja a UN BITMAP que solo se
                    // re-renderiza cuando cambia una de estas claves. La
                    // POSICION actualiza aparte (via state), pero el giro del
                    // bus y la flechita del rumbo viajan POR AQUI: sin el
                    // fotograma como key, el bitmap queda congelado en el
                    // rumbo del nacimiento del marcador. Con la key = frame,
                    // en avenidas rectas no se re-renderiza nada (frame
                    // constante) aunque el bus avance.
                    keys = arrayOf<Any>(bus.id, indiceFotogramaBus(bus.heading), seleccionado),
                    state = MarkerState(position = LatLng(bus.lat, bus.lon)),
                    anchor = BusMarkerAncla,
                    title = L.t("Línea", "Route") + " ${bus.linea}",
                    onClick = {
                        vm.seleccionarBus(bus)
                        true
                    }
                ) {
                    BusMarker3D(
                        linea = bus.linea,
                        color = bus.color,
                        heading = bus.heading,
                        seleccionado = seleccionado
                    )
                }
            }

            // Itinerario a pie + bus (+ transbordo): caminatas punteadas y
            // tramos en bus a DOBLE trazo (blanco grueso + color de la linea),
            // como el TransitMapCanvas de iOS.
            // Guía a pie hasta un destino a un paso: la misma caminata punteada.
            vm.caminataDirecta?.let { directa ->
                val dens = LocalDensity.current
                Polyline(points = directa.coordenadas, color = Secondary, width = with(dens) { 4.dp.toPx() },
                    pattern = listOf(Dash(with(dens) { 3.dp.toPx() }), Gap(with(dens) { 7.dp.toPx() })))
            }
            val it = vm.itinerario
            if (it != null) {
                val dens = LocalDensity.current
                val anchoPie = with(dens) { 4.dp.toPx() }
                val patron = listOf(
                    Dash(with(dens) { 3.dp.toPx() }),
                    Gap(with(dens) { 7.dp.toPx() })
                )
                Polyline(points = it.walkToBoard, color = Secondary, width = anchoPie, pattern = patron)
                Polyline(points = it.walkToDestination, color = Secondary, width = anchoPie, pattern = patron)
                Polyline(points = it.busDibujo, color = AppSurface, width = with(dens) { 8.dp.toPx() }, zIndex = 1f)
                Polyline(points = it.busDibujo, color = it.ruta.color, width = with(dens) { 5.dp.toPx() }, zIndex = 2f)
                it.transbordo?.let { t ->
                    // Caminata de conexion + segundo micro con SU color.
                    Polyline(points = t.caminata, color = Secondary, width = anchoPie, pattern = patron)
                    Polyline(points = t.busDibujo, color = AppSurface, width = with(dens) { 8.dp.toPx() }, zIndex = 1f)
                    Polyline(points = t.busDibujo, color = t.ruta.color, width = with(dens) { 5.dp.toPx() }, zIndex = 2f)
                }

                // Paradas del plan: 1 SUBE (azul); con transbordo ademas
                // 2 BAJA (primer micro, naranja), 3 CAMBIA (color de la
                // segunda linea) y 4 BAJA final (fucsia).
                MarkerComposable(
                    state = MarkerState(it.board.coordinate),
                    anchor = Offset(0.5f, 1f),
                    title = it.board.nombre
                ) {
                    MarcadorParada("1", L.t("SUBE", "BOARD"), Secondary)
                }
                it.transbordo?.let { t ->
                    MarkerComposable(
                        state = MarkerState(it.firstAlight.coordinate),
                        anchor = Offset(0.5f, 1f),
                        title = it.firstAlight.nombre
                    ) {
                        MarcadorParada("2", L.t("BAJA", "EXIT"), NaranjaAdvertencia)
                    }
                    MarkerComposable(
                        state = MarkerState(t.board.coordinate),
                        anchor = Offset(0.5f, 1f),
                        title = t.board.nombre
                    ) {
                        MarcadorParada("3", L.t("CAMBIA", "CHANGE"), t.ruta.color)
                    }
                }
                MarkerComposable(
                    state = MarkerState(it.alight.coordinate),
                    anchor = Offset(0.5f, 1f),
                    title = it.alight.nombre
                ) {
                    MarcadorParada(
                        if (it.transbordo == null) "2" else "4",
                        L.t("BAJA", "EXIT"),
                        AppPrimary
                    )
                }
            }

            // Marcador del destino buscado (iOS lo oculta si es la UTP; y si
            // el pin colocado por el usuario ES el destino, manda el pin).
            vm.destinoSeleccionado?.let { d ->
                val pin = marcadorUsuario
                val pinEsDestino = pin != null && pin.latitude == d.lat && pin.longitude == d.lon
                if (d.label != "UTP" && !pinEsDestino) {
                    MarkerComposable(
                        state = MarkerState(LatLng(d.lat, d.lon)),
                        anchor = Offset(0.5f, 1f),
                        title = d.label
                    ) {
                        MarcadorDestinoBuscado(d.label)
                    }
                }
            }

            // Pin colocado por el usuario (MarcadorPin iOS): tocarlo lo quita.
            marcadorUsuario?.let { pin ->
                MarkerComposable(
                    state = MarkerState(pin),
                    anchor = Offset(0.5f, 1f),
                    title = L.t("Mi punto", "My point"),
                    onClick = {
                        despejarMarcador()
                        true
                    }
                ) {
                    MarcadorPinColocado()
                }
            }

            // Recorrido de ruta: pospuesto a propósito (ver TODO en MapaViewModel.kt).

            // Viaje activo: el mapa dibuja el recorrido DECLARADO con doble
            // trazo (blanco grueso + primario), como el TransitMapCanvas iOS.
            rutaViaje?.let { rv ->
                val vigente = catalogoAvisos[rv.routeId]?.let { RecorridoVigente.aplicar(avisos, it).shape } ?: rv.shape
                Polyline(points = vigente, color = AppSurface, width = 10f, zIndex = 3f)
                Polyline(points = vigente, color = AppPrimary, width = 7f, zIndex = 4f)
            }
        }

        // Punto GPS como capa sobre el mapa (1a3ada6 de iOS): buses y paraderos
        // ya no lo tapan. No recibe toques, así que el marcador que dejó el
        // usuario sigue respondiendo aunque el punto quede sobre su punta.
        if (mapaConfigurado) ubicacionUsuario?.let { pos ->
            MarcadorUsuarioProyectado(vm.cameraPositionState, pos, Modifier.fillMaxSize().padding(top = with(LocalDensity.current) {
                WindowInsets.statusBars.getTop(this).toDp()
            }))
        }

        // Ui Flotante
        if (!detalleBusVisible) Column(modifier = Modifier.fillMaxSize()) {
            if (!mapaConfigurado) {
                Text(L.t("Mapa sin configurar. Puedes consultar los buses en las tarjetas.", "Map not configured. You can still browse the bus cards."), modifier = Modifier.fillMaxWidth().statusBarsPadding().background(AppSurface).padding(12.dp), color = OnSurface)
            }
            if (ConexionInstalacionStore.autorizacionRechazada) {
                Text(L.t("La cuenta de transporte no fue autorizada. Revísala en Perfil.", "The transport account was not authorized. Review it in Profile."), modifier = Modifier.fillMaxWidth().background(AppSurface).padding(12.dp), color = AppError)
            }
            if (!viajeActivo && !modoColocarMarcador) {
                // Header: "Mapa" o "Buses UTP" según el modo de transporte;
                // con flota real, badge de frescura de las posiciones. Como el
                // buscador, se aparta mientras hay una guía a la vista (iOS).
                if (!vm.mostrandoGuia) MapaHeader(
                    onMenuClick = { mostrarDrawer = true },
                    // Enfocable también en modo táctil: el foco vuelve aquí al cerrar el menú.
                    menuModifier = Modifier.ordenBotonMenu().focusRequester(focoMenu).focusable(),
                    titulo = if (TransporteApp.busesUTPActivos) L.t("Buses UTP", "UTP buses") else null,
                    fuenteReal = vm.fuenteFlota == FuenteFlota.REAL,
                    datosRecientes = vm.hayPosicionesRealesRecientes
                )

                // Cápsula de estado de la contribución (baliza del pasajero):
                // visible solo si el usuario la activó en Ajustes (Fase 5).
                val contribucionActiva by PassiveTrackingCoordinator.consentimiento.collectAsState()
                if (contribucionActiva) {
                    EstadoContribucion(modifier = Modifier.padding(horizontal = 16.dp))
                }

                // Search panel: se aparta en cuanto hay un itinerario resuelto;
                // vuelve al limpiar la ruta (la X de la guía), como en iOS.
                if (!vm.mostrandoGuia) SearchPanel(
                    vm = vm,
                    onAbrirBusqueda = { mostrarBuscarDestino = true },
                    onSearch = { focusManager.clearFocus() },
                    modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)
                )

                // Resumen del itinerario a pie + bus (Fase 3): pasos, precio y
                // ETA, con la invitacion "¿Ya subiste?" al pie (Fase 9).
                vm.destinoSeleccionado?.let { destino ->
                    ResumenItinerario(
                        destino = destino.label,
                        calculando = vm.calculandoItinerario,
                        itinerario = vm.itinerario,
                        caminata = vm.caminataDirecta,
                        mensaje = vm.mensajeRuta,
                        onQuitar = { vm.limpiar() },
                        onAlternativas = { mostrarAlternativas = true },
                        opciones = vm.destacadas.map { it.plan }.ifEmpty { vm.alternativas.take(3) },
                        onOpcion = vm::seleccionarAlternativa,
                        categorias = { plan -> vm.destacadas.firstOrNull { it.plan.optionID == plan.optionID }?.categorias.orEmpty().sortedBy { it.ordinal } },
                        comprobando = vm.seleccionandoAlternativa,
                        mensajeAlternativa = vm.mensajeAlternativa,
                        hayMasRutas = vm.alternativas.size > 1,
                        onConsultarLocales = if (corredorPromociones.size >= 2 && !consultarLocales &&
                            com.example.rutautpnative.data.google.ServiciosGoogle.claveWeb() != null) { { consultarLocales = true } } else null,
                        onConfirmarAbordo = {
                            cancelarPreguntaViaje()
                            mostrarConfirmacionAbordo = true
                        },
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(top = 8.dp, bottom = 8.dp)
                    )
                }
            } else {
                //----Modo viaje (MapaViajeOverlay iOS): boton de menu propio
                // y aviso "Viaje iniciado" o la tarjeta del viaje; deja libre
                // el centro del mapa y esconde buscador y paneles.----
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = { mostrarDrawer = true },
                        modifier = Modifier
                            .ordenBotonMenu()
                            .focusRequester(focoMenu)
                            .focusable()
                            .size(44.dp)
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(AppSurface)
                    ) {
                        Icon(Icons.Filled.Menu, L.t("Abrir menú", "Open menu"), tint = OnSurface, modifier = Modifier.size(20.dp))
                    }
                    val inicio = viajeIniciadoEn
                    if (avisoViajeVisible && inicio != null) {
                        AvisoViajeIniciado(
                            destino = vm.destinoSeleccionado?.label,
                            viajeIniciadoEn = inicio,
                            onCerrar = { avisoViajeVisible = false },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        TarjetaContribucionViaje(
                            onAbrirDetalles = { mostrarDetallesViaje = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Boton "Mi Ubicacion" GPS: siempre en la misma posicion (derecha,
            // sobre el panel inferior), como en iOS.
            // - Sin permiso: gris, lo pide al tocar.
            // - Con permiso sin fix: primario, recentra al tocar (relanza GPS).
            // - Con posicion: primario, recentra la camara sobre el usuario.
            // Con viaje activo comparte fila con REPORTAR (overlay del iOS).
            // Sin itinerario, encima va el boton de COLOCAR MARCADOR (Fase 5);
            // durante la colocacion ambos se retiran (solo queda el overlay).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // REPORTAR a la izquierda, a la altura de «Mi ubicación», con o sin
                // ruta y durante el viaje (controlesMapaSinRuta de iOS).
                if (!modoColocarMarcador) BotonReportar(onClick = { showReportarSheet = true },
                    modifier = Modifier.padding(start = 20.dp, bottom = 13.dp))
                if (modoColocarMarcador) {
                    // El overlay de colocacion trae sus propios controles.
                } else {
                    Column(horizontalAlignment = Alignment.End) {
                        // Con una ruta solo quedan Reportar y la ubicación (iOS).
                        if (!viajeActivo && !vm.mostrandoGuia) IconoControlMapa(Icons.Filled.QuestionMark,
                            L.t("Leyenda del mapa", "Map legend"), Modifier.padding(end = 20.dp, bottom = 10.dp)) { mostrarLeyenda = true }
                        if (mapaConfigurado && !viajeActivo && !vm.mostrandoGuia) {
                            // Colocar marcador estilo Uber: retira la UI y fija
                            // el punto al parar la camara. Con TalkBack activo,
                            // abre el picker accesible en su lugar.
                            Box(
                                modifier = Modifier
                                    .padding(end = 20.dp, bottom = 10.dp)
                                    .size(44.dp)
                                    .shadow(4.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(SurfaceContainerLow)
                                    .border(0.5.dp, OutlineVariant.copy(alpha = .4f), CircleShape)
                                    .clickable {
                                        focusManager.clearFocus()
                                        if (com.example.rutautpnative.ui.components.AppHaptics.lectorDePantallaActivo()) {
                                            mostrarElegirDestino = true
                                            return@clickable
                                        }
                                        com.example.rutautpnative.ui.components.AppHaptics.impacto()
                                        // Acercar a las calles sin alejar un mapa
                                        // que ya estuviera mas cerca (~350 m).
                                        val actual = vm.cameraPositionState.position
                                        val zoom350m = 16.2f
                                        val nuevoZoom = if (actual.zoom > zoom350m) actual.zoom else zoom350m
                                        scope.launch {
                                            vm.cameraPositionState.animate(
                                                com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(
                                                    actual.target, nuevoZoom
                                                )
                                            )
                                        }
                                        modoColocarMarcador = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.PinDrop,
                                    contentDescription = L.t("Colocar un marcador en el mapa", "Drop a marker on the map"),
                                    tint = OnSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        // Llamadas a mano durante el viaje: el 105 y los contactos.
                        if (viajeActivo) BotonesEmergenciaViaje(Modifier.padding(end = 20.dp, bottom = 12.dp))
                        if (mapaConfigurado) Box(
                            modifier = Modifier
                                .padding(end = 20.dp, bottom = 8.dp)
                                .size(44.dp)
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(SurfaceContainerLowest)
                                .clickable {
                                    // El toque manda: no repetir después el acercamiento automático.
                                    enfoqueCancelado = vm.enfoqueItinerarioTick
                                    if (!autorizadoGPS) permisosUbicacion.launchMultiplePermissionRequest()
                                    else vm.recenterOnUser()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (autorizadoGPS) Icons.Filled.NearMe else Icons.Filled.LocationOff,
                                contentDescription = L.t("Centrar en mi ubicación", "Center on my location"),
                                tint = if (autorizadoGPS && vm.userRealCoordinate != null) AcentoInterfaz else OnSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Bottom panel: colapsable a solo el icono de bus (Fase 5, iOS
            // idem); durante la colocación del marcador se retira.
            if (!viajeActivo && !modoColocarMarcador && vm.mostrandoGuia) {
                // Con la guía, los controles quedan sobre el borde inferior (iOS: 56 pt).
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            } else if (!viajeActivo && !modoColocarMarcador) {
                Box(Modifier.onSizeChanged { altoPanelInferior = with(densidadPantalla) { it.height.toDp() } }) {
                BottomPanel(
                    cargando = vm.cargandoCatalogo,
                    fallo = vm.errorCatalogo,
                    onReintentar = vm::reintentarCatalogo,
                    buses = vm.busesDelPanel,
                    hayLineas = vm.rutasCercanas.isNotEmpty(),
                    fuenteReal = vm.fuenteFlota == FuenteFlota.REAL,
                    problema = vm.problemaFlota,
                    utpPendiente = TransporteApp.rutasUTPPendientes,
                    colapsado = false,
                    onAlternarColapso = {},
                    onSeleccionarBus = { vm.seleccionarBus(it) }
                )
                }
                if (navVisible) Spacer(modifier = Modifier.height(altoBarraInferior))
                else Spacer(Modifier.navigationBarsPadding())
            } else if (viajeActivo) {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }

        // OVERLAY DE COLOCACIÓN DEL MARCADOR (MarkerPlacementOverlay iOS):
        // pin elevado + anillo en el centro, instrucción y Cancelar. Los
        // elementos no clicables dejan pasar los gestos al mapa, que es quien
        // coloca el punto; solo Cancelar recibe toques.
        if (modoColocarMarcador) {
            // Pin en colocación: anillo en el centro + pin elevado encima.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = AppPrimary,
                    modifier = Modifier
                        .offset(y = (-26).dp)
                        .size(40.dp)
                )
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .offset(y = 6.dp)
                        .graphicsLayer {
                            // Anillo hundido: solo contorno, sin bloquear gestos.
                            alpha = 0.9f
                        }
                        .drawBehind {
                            drawCircle(
                                color = AppPrimary.copy(alpha = 0.9f),
                                radius = size.minDimension / 2f,
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = espacioNav + 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.TouchApp, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text(
                        L.t(
                            "Pon el círculo sobre tu destino. Al parar 1 s, se calcula la ruta",
                            "Place the circle over your destination. Pause for 1 s to calculate the route"
                        ),
                        style = BodyXsMedium, color = Color.White,
                        modifier = Modifier.width(240.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                Box(
                    modifier = Modifier
                        .shadow(4.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(AppSurface)
                        .clickable { cancelarMarcador() }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Close, null, tint = OnSurface, modifier = Modifier.size(13.dp))
                        Text(L.t("Cancelar", "Cancel"), style = BodySmMedium, color = OnSurface)
                    }
                }
            }
        }

        // POPUP DETALLE DE BUS (encima del panel inferior, como el
        // BusDetailPopup de iOS). Con viaje activo no aparece (iOS idem).
        AnimatedVisibility(
            visible = detalleBusVisible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = espacioNav + 8.dp)
        ) {
            vm.busSeleccionado?.let { bus ->
                BusDetailPopup(
                    bus = bus,
                    onClose = { vm.seleccionarBus(null) },
                    onVerMicro = if (mapaConfigurado) ({ vm.centrarBus(bus) }) else null,
                    onVerRuta = {
                        vm.seleccionarBus(null)
                        // Abre el detalle de ESA línea en Rutas, no la lista.
                        router.rutaPendiente = bus.rutaId
                        router.navigate(AppScreen.Rutas)
                    }
                )
            }
        }

        // Nav boton: con viaje activo se retira (el mapa queda a pantalla
        // completa con los controles del viaje, igual que el iOS).
        if (navVisible) {
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                BottomNavBar(router, Modifier.onSizeChanged {
                    altoBarraInferior = with(densidadPantalla) { it.height.toDp() }
                })
            }
        }

    }

    if (mostrarDrawer) SideDrawer(router = router, onClose = {
        restaurarFocoMenu = true
        mostrarDrawer = false
    })

    if (mostrarLeyenda) MapaLeyendaSheet(vm) { mostrarLeyenda = false }
    if (mostrarBuscarDestino) BuscarDestinoSheet(vm) { mostrarBuscarDestino = false }
    negocioSeleccionado?.let { negocio ->
        com.example.rutautpnative.ui.screens.NegocioDetalleSheet(negocio,
            ubicacionUsuario ?: LatLng(negocio.latitud, negocio.longitud)) { negocioSeleccionado = null }
    }
    localSeleccionado?.let { local -> AlertDialog(onDismissRequest = { localSeleccionado = null }, title = { Text(local.nombre) },
        text = { Column { Text(local.direccion); Text(L.t("Lugar de Google Maps", "Google Maps place"), style = BodyXs, color = OnSurfaceVariant) } },
        confirmButton = { TextButton(onClick = { localSeleccionado = null }) { Text(L.t("Cerrar", "Close")) } }) }

    if (showReportarSheet) {
        com.example.rutautpnative.ui.components.ReportarIncidenteSheet(
            onDismiss = { showReportarSheet = false },
            onAbrirCambios = { showReportarSheet = false; grupoAvisos = emptySet(); mostrarCambiosRuta = true }
        )
    }

    // Cambios de ruta (Fase 8): obras/cierre/desvio confirmados por la
    // comunidad via MQTT (dos cuentas, 15 min de vigencia).
    if (mostrarCambiosRuta) {
        RouteChangesSheet(rutaInicial = router.cambioRutaPendiente, avisoIds = grupoAvisos, onDismiss = { mostrarCambiosRuta = false; grupoAvisos = emptySet(); router.cambioRutaPendiente = null; router.consultaCambiosPendiente = false })
    }

    //----"Elegir en el mapa" (Fase 4): picker a pantalla completa +----
    //----geocodificacion inversa (calle + sublocalidad + ciudad).        ----
    if (mostrarElegirDestino) {
        MapaUbicacionPicker(
            inicial = null,
            titulo = L.t("Arrastra el mapa hasta tu destino", "Drag the map to your destination"),
            textoConfirmar = L.t("Usar este destino", "Use this destination"),
            onConfirmar = { punto ->
                scope.launch {
                    val titulo = Geocodificacion.direccionDe(punto, context)
                        ?: L.t("Punto en el mapa", "Point on the map")
                    vm.seleccionarLugarExterno(titulo, punto.latitude, punto.longitude)
                }
            },
            onCerrar = { mostrarElegirDestino = false }
        )
    }

    //----Destinos guardados (drawer de búsqueda, Fase 5): paraderos y----
    //----lugares; elegir uno calcula la ruta desde la ubicación actual.----
    if (mostrarDestinosGuardados) {
        DestinosGuardadosSheet(
            onSeleccionar = { lugar ->
                mostrarDestinosGuardados = false
                val lat = lugar.lat ?: return@DestinosGuardadosSheet
                val lon = lugar.lon ?: return@DestinosGuardadosSheet
                marcadorUsuario = null
                vm.seleccionarLugarExterno(lugar.nombre, lat, lon)
            },
            onAdministrarParaderos = {
                mostrarDestinosGuardados = false
                router.navigate(AppScreen.Seguridad)
            },
            onCerrar = { mostrarDestinosGuardados = false }
        )
    }

    //----"¿Ya subiste? Confirma tu línea" (Fase 9)----
    if (mostrarConfirmacionAbordo) {
        HojaConfirmacionAbordaje(
            rutaSugeridaID = vm.itinerario?.ruta?.id,
            itinerario = vm.itinerario,
            onRecordarMasTarde = { programarPreguntaViaje(120) },
            onCerrar = { mostrarConfirmacionAbordo = false }
        )
    }

    //----Detalles del viaje activo: ocupacion, estado, cambio de linea----
    if (mostrarDetallesViaje) {
        HojaDetallesViaje(onCerrar = { mostrarDetallesViaje = false }, itinerario = vm.itinerario)
    }
}

/// Chips de destino: sede de trabajo (si es la referencia) + fijos
/// (UTP/Centro/Huanchaco, con clave de seña) + lugares guardados del usuario
/// con coordenada, sin duplicar los fijos por nombre, tope 6 — el
/// refrescarDestinos del iOS. Con sede activa el chip UTP se retira y la sede
/// encabeza la fila.
private fun chipsDesde(lugares: List<LugarGuardado>, sede: SedeTrabajo?): List<DestinoChip> {
    val fijos = buildList {
        if (sede == null) {
            add(DestinoChip(2, "UTP", Icons.Filled.School, GTFSRepository.coordenadaUTP.latitude, GTFSRepository.coordenadaUTP.longitude))
        }
        add(DestinoChip(4, L.t("Centro", "Downtown"), Icons.Filled.Business, -8.1090, -79.0270))
        add(DestinoChip(5, "Huanchaco", Icons.Filled.BeachAccess, -8.0825, -79.1197))
    }
    val nombresFijos = fijos.map { it.label.lowercase() }.toSet()
    val deLugares = lugares
        .filter { it.nombre.lowercase() !in nombresFijos && it.lat != null && it.lon != null }
        .mapNotNull { lugar ->
            val lat = lugar.lat ?: return@mapNotNull null
            val lon = lugar.lon ?: return@mapNotNull null
            DestinoChip(
                id = "lug|${lugar.nombre}".hashCode(),
                label = lugar.nombre,
                icon = com.example.rutautpnative.ui.components.iconoParaLugar(lugar),
                lat = lat,
                lon = lon
            )
        }
    val chipSede = sede?.let {
        DestinoChip(900, it.nombre, Icons.Filled.LocationCity, it.lat, it.lon)
    }
    val conSede = (if (chipSede != null) listOf(chipSede) else emptyList()) + fijos + deLugares
    return conSede.take(6)
}

//----Cápsula de estado de la contribución (estadoContribucion del iOS)----
@Composable
private fun EstadoContribucion(modifier: Modifier = Modifier) {
    val estadoPublicador by PassiveTrackingCoordinator.estadoPublicador.collectAsState()
    val mensaje by PassiveTrackingCoordinator.mensajeEstado.collectAsState()

    val (color, etiqueta) = when (estadoPublicador) {
        MQTTObservationPublisher.EstadoPublicador.CONECTADO ->
            VerdeExito to L.t("Conectado", "Connected")
        MQTTObservationPublisher.EstadoPublicador.CONECTANDO ->
            NaranjaAdvertencia to L.t("Conectando…", "Connecting…")
        MQTTObservationPublisher.EstadoPublicador.FALLO ->
            AppError to L.t("Sin conexión", "Offline")
        MQTTObservationPublisher.EstadoPublicador.INACTIVO ->
            OnSurfaceVariant.copy(alpha = 0.6f) to L.t("Inactivo", "Inactive")
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(AppSurface.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            if (mensaje.isNotBlank()) mensaje else etiqueta,
            style = BodyXs, color = OnSurfaceVariant, maxLines = 1
        )
    }
}

// Header
@Composable
internal fun MapaHeader(onMenuClick: () -> Unit, titulo: String? = null, fuenteReal: Boolean = false,
    datosRecientes: Boolean = false, menuModifier: Modifier = Modifier) {
    // MapHeaderView de iOS: botón de menú circular, título, estado de los
    // datos en vivo, icono del mapa y una línea fina al pie.
    Column(Modifier.fillMaxWidth().background(AppSurface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = { com.example.rutautpnative.ui.components.AppHaptics.impacto(); onMenuClick() },
                modifier = menuModifier.size(44.dp).clip(CircleShape).background(SurfaceContainer)
                    .border(0.5.dp, OutlineVariant.copy(alpha = .35f), CircleShape)) {
                Icon(Icons.Filled.Menu, L.t("Abrir menú", "Open menu"), tint = AcentoInterfaz)
            }
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(titulo ?: L.t("Mapa", "Map"), style = HeadlineLg, color = OnSurface, modifier = Modifier.semantics { heading() })
                if (fuenteReal) Text(if (datosRecientes) L.t("DATOS RECIENTES", "RECENT DATA") else L.t("ESPERANDO DATOS", "WAITING FOR DATA"),
                    style = LabelCapsMd, color = OnSurfaceVariant,
                    modifier = Modifier.semantics {
                        contentDescription = if (datosRecientes) L.t("Posiciones recientes de vehículos", "Recent vehicle positions")
                        else L.t("Esperando posiciones de vehículos", "Waiting for vehicle positions")
                    })
            }
            Icon(Icons.Outlined.Map, null, tint = AcentoInterfaz)
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineVariant.copy(alpha = .25f))
    }
}

/** Botón REPORTAR del mapa (botonReportar de iOS): cápsula con sombra del color primario. */
@Composable
private fun BotonReportar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .shadow(8.dp, CircleShape, ambientColor = AppPrimary.copy(alpha = .35f), spotColor = AppPrimary.copy(alpha = .35f))
            .clip(CircleShape)
            .background(PrimaryFill)
            .senableAccion("mapa.reportar", onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Filled.Warning, null, tint = OnPrimaryFill, modifier = Modifier.size(14.dp))
        Text(L.t("REPORTAR", "REPORT"), style = LabelCapsMd, color = OnPrimaryFill)
    }
}

/** Botón redondo de los controles del mapa (IconoControlMapa de iOS). */
@Composable
private fun IconoControlMapa(icono: ImageVector, descripcion: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(SurfaceContainerLow)
            .border(0.5.dp, OutlineVariant.copy(alpha = .4f), CircleShape)
            .clickable(role = Role.Button) { com.example.rutautpnative.ui.components.AppHaptics.impacto(); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icono, descripcion, tint = OnSurface, modifier = Modifier.size(20.dp))
    }
}

/** Alto que dejan libre abajo Reportar y la ubicación mientras se ve la guía. */
private val MARGEN_CONTROLES_GUIA = 110.dp

private fun Modifier.ordenBotonMenu(): Modifier = semantics(mergeDescendants = true) { traversalIndex = -1f }

// Panel de busqueda (MapSearchPanel de iOS): barra que abre la hoja de
// búsqueda y destinos rápidos. Sin red busca entre paraderos y guardados.
@Composable
private fun SearchPanel(
    vm: MapaViewModel,
    onAbrirBusqueda: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val offline = com.example.rutautpnative.data.ConectividadService.soloDatosLocales
    val guia = if (offline) L.t("Paradero o lugar guardado", "Stop or saved place") else L.t("¿A dónde vas hoy?", "Where to today?")
    val texto = vm.destinoSeleccionado?.label
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = AppSurface.copy(alpha = .94f)),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, OutlineVariant.copy(alpha = .30f)),
        elevation = CardDefaults.cardElevation(2.dp), modifier = modifier) {
        Column(Modifier.padding(10.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceContainerLow)
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = 44.dp).clickable(onClick = onAbrirBusqueda)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = guia
                        texto?.let { stateDescription = it }
                    },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(if (offline) Icons.Filled.WifiOff else Icons.Filled.Search, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
                    Text(texto ?: guia, style = BodyMd, color = if (texto == null) OnSurfaceVariant else OnSurface,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                if (texto != null) IconButton(onClick = { vm.limpiar(); onSearch() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Cancel, L.t("Borrar destino y ruta", "Clear destination and route"), tint = OnSurfaceVariant.copy(alpha = .5f))
                }
            }
            // Destinos rápidos
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp, start = 2.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                vm.destinos.forEach { destino ->
                        // Las claves de señas se mapean por ID (no por label) para no
                        // romperse al traducir; el texto mostrado va por L.t.
                        val claveSenia = when (destino.id) {
                            2 -> "mapa.destino.utp"
                            4 -> "mapa.destino.centro"
                            5 -> "mapa.destino.huanchaco"
                            else -> null
                        }
                        val etiqueta = when (destino.id) {
                            2 -> "UTP"
                            4 -> L.t("Centro", "Downtown")
                            5 -> "Huanchaco"
                            else -> destino.label
                        }
                        DestinoChipItem(
                            destino = destino.copy(label = etiqueta),
                            isActive = vm.destinoSeleccionado?.let { it.id == destino.id && it.lat == destino.lat && it.lon == destino.lon } == true,
                            onClick = {
                                // Chip señable (Fase 6): con el modo activo,
                                // tarjeta 3 s y LUEGO selecciona el destino.
                                if (claveSenia != null) {
                                    SeniasOverlay.ejecutarTrasVerSenia(claveSenia) {
                                        onSearch(); vm.seleccionar(destino)
                                    }
                                } else {
                                    onSearch(); vm.seleccionar(destino)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

/** Destino rápido (chip de MapSearchPanel en iOS): cápsula con check si está elegido. */
@Composable
private fun DestinoChipItem(destino: DestinoChip, isActive: Boolean, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clickable(onClick = onClick)
        .semantics(mergeDescendants = true) {
            role = Role.Button
            selected = isActive
        }, contentAlignment = Alignment.Center) {
        Row(
            Modifier.heightIn(min = 34.dp).clip(CircleShape)
                .background(if (isActive) AcentoInterfaz.copy(alpha = .12f) else SurfaceContainerLow)
                .border(0.5.dp, if (isActive) AcentoInterfaz.copy(alpha = .45f) else Color.Transparent, CircleShape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(destino.icon, null, tint = AcentoInterfaz, modifier = Modifier.size(16.dp))
            Text(destino.label, style = BodySmMedium, color = OnSurface, maxLines = 1)
            if (isActive) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz, modifier = Modifier.size(14.dp))
        }
    }
}

// Boton del panel
@Composable
internal fun BottomPanel(buses: List<BusAnimado>, fuenteReal: Boolean, utpPendiente: Boolean,
    colapsado: Boolean, onAlternarColapso: () -> Unit, onSeleccionarBus: (BusAnimado) -> Unit,
    cargando: Boolean = false, fallo: Boolean = false, onReintentar: () -> Unit = {}, problema: ProblemaFlota? = null,
    hayLineas: Boolean = true) {
    Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, AppBackground.copy(alpha = .92f), AppBackground))).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!colapsado) {
            when (estadoPanelMapa(cargando, fallo, utpPendiente, buses.isNotEmpty(), fuenteReal)) {
                EstadoPanelMapa.CARGANDO -> androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(2) { Surface(Modifier.width(180.dp).height(84.dp), shape = RoundedCornerShape(16.dp), color = SurfaceContainerLow) {
                        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp), color = AcentoInterfaz) }
                    } }
                }
                EstadoPanelMapa.CON_BUSES -> androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(buses.size, key = { buses[it].id }) { index -> BusCard(buses[index]) { onSeleccionarBus(buses[index]) } }
                }
                else -> Surface(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 92.dp), shape = RoundedCornerShape(12.dp), color = SurfaceContainerLow) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(when {
                            fallo -> L.t("No se pudo cargar el catálogo de rutas.", "Could not load the route catalog.")
                            utpPendiente -> TransporteApp.mensajePendiente
                            problema == ProblemaFlota.RECONECTANDO -> L.t("Reconectando con el servidor de transporte…", "Reconnecting to the transit server…")
                            problema == ProblemaFlota.SIN_POSICIONES || problema == ProblemaFlota.SIN_CONTROL ->
                                L.t("Revisa los permisos de tu cuenta en Perfil → Conexión de transporte.", "Check your account permissions in Profile → Transport connection.")
                            problema == ProblemaFlota.ALMACENAMIENTO -> L.t("No se pudo verificar la información de la flota.", "Could not verify fleet information.")
                            !hayLineas -> L.t("No encontramos líneas cerca de este punto", "No lines were found near this point")
                            fuenteReal -> L.t("Aún no hay posiciones recientes para estas líneas", "There are no recent positions for these lines yet")
                            else -> L.t("No hay transportes para mostrar.", "No transport to show.")
                        }, style = BodySm, color = OnSurfaceVariant)
                        if (fallo) OutlinedButton(onClick = onReintentar) { Text(L.t("Reintentar", "Try again")) }
                    }
                }
            }
        }
    }
}

//----Pin colocado por el usuario (MarcadorPin iOS, forma de gota)----
// Tocable: quita el pin (y limpia la ruta si el pin era el destino actual).
@Composable
private fun MarcadorPinColocado() {
    Box(
        modifier = Modifier
            .size(width = 30.dp, height = 40.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            // Gota: circulo + triangulo hacia la punta (anclada abajo-centro).
            val ancho = size.width
            val alto = size.height
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(ancho / 2f, alto)                       // punta
                cubicTo(ancho * 0.05f, alto * 0.55f, 0f, alto * 0.38f, 0f, alto * 0.30f)
                lineTo(0f, alto * 0.28f)
                arcTo(
                    androidx.compose.ui.geometry.Rect(0f, 0f, ancho, alto * 0.56f),
                    180f, 180f, true
                )
                lineTo(ancho / 2f, alto)
                close()
            }
            drawPath(path, AppPrimary)
            drawCircle(Color.White, radius = ancho * 0.14f, center = androidx.compose.ui.geometry.Offset(ancho / 2f, alto * 0.28f))
        }
    }
}

//----Resumen del itinerario (puerto del resumenItinerario de iOS)----
@OptIn(ExperimentalMaterial3Api::class)
//----Resumen de la ruta (RouteSummaryPanel de iOS)----
// Tarjeta compacta para que el recorrido se vea en el mapa: el resumen se
// desplaza si hace falta y las acciones quedan siempre a la vista debajo.
@Composable
private fun ResumenItinerario(
    destino: String,
    calculando: Boolean,
    itinerario: TransitPlanner.Plan?,
    caminata: CaminataDirecta? = null,
    mensaje: String?,
    onQuitar: () -> Unit,
    onConfirmarAbordo: (() -> Unit)? = null,
    onAlternativas: (() -> Unit)? = null,
    opciones: List<TransitPlanner.Plan> = emptyList(),
    onOpcion: (TransitPlanner.Plan) -> Unit = {},
    onConsultarLocales: (() -> Unit)? = null,
    categorias: (TransitPlanner.Plan) -> List<TransitPlanner.Categoria> = { emptyList() },
    comprobando: Boolean = false,
    mensajeAlternativa: String? = null,
    hayMasRutas: Boolean = false,
    modifier: Modifier = Modifier
) {
    var detalles by remember { mutableStateOf(false) }
    // Como opcionesResumen de iOS: las destacadas y, si la instalada no está
    // entre ellas, primero la instalada y luego dos más. La instalada se
    // muestra con su caminata real.
    val paginas = itinerario?.let { plan ->
        val base = if (opciones.any { it.optionID == plan.optionID }) opciones else listOf(plan) + opciones.take(2)
        base.map { if (it.optionID == plan.optionID) plan else it }
    }.orEmpty()
    val indice = paginas.indexOfFirst { it.optionID == itinerario?.optionID }.coerceAtLeast(0)
    val visible = paginas.getOrNull(indice)
    val mostrarAcciones = visible != null
    val puedeConfirmar = !calculando && !comprobando && onConfirmarAbordo != null && visible != null

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AppSurface, contentColor = OnSurface),
        elevation = CardDefaults.cardElevation(3.dp),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, OutlineVariant.copy(alpha = .35f)),
        modifier = modifier
            .fillMaxWidth()
            .tambaleoCaminata(caminata != null)
            .semantics { contentDescription = L.t("Guía de la ruta", "Route guide") }
    ) {
        Column(
            Modifier
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // El paginador comparte la fila del título: ahorra una fila entera.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(L.t("Hacia ", "To ") + destino, style = BodySmMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = OnSurface, modifier = Modifier.weight(1f).semantics { heading() })
                if (mostrarAcciones && paginas.size > 1) {
                    BotonPagina(anterior = true, activo = indice > 0) { onOpcion(paginas[indice - 1]) }
                    Text("${indice + 1}/${paginas.size}", style = BodyXsMedium, color = OnSurfaceVariant,
                        modifier = Modifier.semantics {
                            contentDescription = L.f("Ruta {0} de {1}", "Route {0} of {1}", "${indice + 1}", "${paginas.size}")
                        })
                    BotonPagina(anterior = false, activo = indice + 1 < paginas.size) { onOpcion(paginas[indice + 1]) }
                }
                IconButton(onClick = onQuitar, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Close, L.t("Quitar ruta", "Clear route"), tint = OnSurfaceVariant)
                }
            }
            Column(Modifier.padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (calculando) Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AppPrimary)
                        Text(L.t("Buscando paradero y transporte…", "Finding stop and route…"), style = BodySm)
                    }
                    // Si la búsqueda tarda, un micro recorre la ventana hasta que llega la ruta.
                    BusEsperaRuta()
                }
                if (caminata != null) {
                    // A un paso: ni micros ni acciones de viaje, solo los negocios por si
                    // algo queda de camino.
                    CaminataDirectaResumen(caminata)
                    onConsultarLocales?.let { FilaNegociosRuta(it) }
                } else if (visible != null) {
                    ResumenCompacto(visible, categorias(visible))
                    if (comprobando) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = OnSurfaceVariant)
                        Text(L.t("Comprobando caminatas…", "Checking walks…"), style = BodyXs, color = OnSurfaceVariant)
                    }
                    if (puedeConfirmar) onConsultarLocales?.let { FilaNegociosRuta(it) }
                    if (visible.ruta.recorridoConCambios || visible.transbordo?.ruta?.recorridoConCambios == true) {
                        AvisoResumen(Icons.Filled.Warning, L.t("RECORRIDO CON CAMBIOS", "ROUTE WITH CHANGES"), AppError)
                    }
                    AvisoCaminataLarga(visible)
                }
                mensaje?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
                if (visible == null && caminata == null && opciones.isNotEmpty() && onAlternativas != null) {
                    TextButton(onClick = onAlternativas, modifier = Modifier.heightIn(min = 44.dp)) {
                        Icon(Icons.AutoMirrored.Filled.FormatListBulleted, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(L.t("Ver otras rutas", "See other routes"), color = AcentoInterfaz)
                    }
                }
                mensajeAlternativa?.let { AvisoResumen(Icons.Filled.Warning, it, OnSurfaceVariant) }
            }
        }
        if (mostrarAcciones) {
            // Acción principal y secundarias en una sola fila, siempre a la vista.
            Row(
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BotonYaSubi(puedeConfirmar, Modifier.weight(1f)) { onConfirmarAbordo?.invoke() }
                AccionResumen(Icons.Outlined.Info, L.t("Ver detalles", "View details")) { detalles = true }
                if (hayMasRutas && onAlternativas != null) {
                    AccionResumen(Icons.AutoMirrored.Filled.FormatListBulleted, L.t("Ver otras rutas", "See other routes"), onAlternativas)
                }
            }
        }
    }
    if (detalles && visible != null) {
        GuiaRutaSheet(
            plan = visible,
            categorias = categorias(visible),
            instalada = visible.optionID == itinerario?.optionID,
            comprobando = comprobando,
            puedeConfirmar = puedeConfirmar,
            onCerrar = { detalles = false },
            onConfirmar = {
                detalles = false
                onConfirmarAbordo?.invoke()
            }
        )
    }
}

/** «‹» y «›» del paginador: no dan la vuelta, como en iOS. */
@Composable
private fun BotonPagina(anterior: Boolean, activo: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = activo, modifier = Modifier.size(44.dp)) {
        Icon(
            if (anterior) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
            if (anterior) L.t("Ruta anterior", "Previous route") else L.t("Ruta siguiente", "Next route"),
            tint = if (activo) AcentoInterfaz else OnSurfaceVariant.copy(alpha = .38f)
        )
    }
}

/** Tres filas: línea y tiempo; categorías; caminata para subir y transbordos. */
@Composable
private fun ResumenCompacto(plan: TransitPlanner.Plan, categorias: List<TransitPlanner.Categoria>) {
    val minutos = max(1, kotlin.math.ceil(plan.viajeEstimadoSeg / 60).toInt())
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics(mergeDescendants = true) { }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineasViaje(plan, Modifier.weight(1f))
            Text("~" + L.f("{0} min", "{0} min", minutos.toString()), style = HeadlineXs, color = OnSurface)
        }
        Text(textoCategorias(categorias), style = BodyXsMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = OnSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DirectionsWalk, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
            Text(textoCaminataSubida(plan) + " · " + textoTransbordos(plan), style = BodyXs, color = OnSurfaceVariant)
        }
    }
}

private fun textoCategorias(categorias: List<TransitPlanner.Categoria>): String =
    if (categorias.isEmpty()) L.t("Tu elección", "Your choice") else categorias.joinToString(" · ") {
        when (it) {
            TransitPlanner.Categoria.RECOMENDADA -> L.t("Recomendada", "Recommended")
            TransitPlanner.Categoria.MAS_RAPIDA -> L.t("Más rápida", "Fastest")
            TransitPlanner.Categoria.SUBIDA_CERCANA -> L.t("Más cercana", "Closest boarding")
        }
    }

private fun textoCaminataSubida(plan: TransitPlanner.Plan): String = L.f(
    "{0} min a pie para subir · {1} m", "{0} min walk to board · {1} m",
    kotlin.math.ceil(plan.caminataBoardMetros / 1.4 / 60).toInt().toString(),
    kotlin.math.ceil(plan.caminataBoardMetros).toInt().toString()
)

private fun textoTransbordos(plan: TransitPlanner.Plan): String =
    if (plan.transbordo == null) L.t("Sin transbordos", "No transfers") else L.t("1 transbordo", "1 transfer")

/** La identidad de la línea se lee en tinta neutra; su color queda en el indicador. */
@Composable
private fun IdentidadLinea(ruta: RutaGTFS) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(2.dp)).background(ruta.color))
        Text(ruta.lineaConLetra, style = BodySmMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = OnSurface, maxLines = 2)
    }
}

@Composable
private fun LineasViaje(plan: TransitPlanner.Plan, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IdentidadLinea(plan.ruta)
        plan.transbordo?.let { t ->
            Icon(Icons.AutoMirrored.Filled.ArrowForward, L.t("1 transbordo", "1 transfer"),
                tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
            IdentidadLinea(t.ruta)
        }
    }
}

/** Ningún micro llega más cerca: la opción es una sugerencia y dice dónde bajar, o dónde subir. */
@Composable
private fun AvisoCaminataLarga(plan: TransitPlanner.Plan) {
    val texto = when {
        plan.caminataDestinoMetros > TransitPlanner.RADIO_PIE_METROS -> L.f(
            "Ningún micro llega más cerca. Baja en {0} y camina {1} m hasta tu destino.",
            "No bus gets any closer. Get off at {0} and walk {1} m to your destination.",
            plan.alight.nombre, kotlin.math.ceil(plan.caminataDestinoMetros).toInt().toString())
        plan.caminataBoardMetros > TransitPlanner.RADIO_PIE_METROS -> L.f(
            "Ningún micro pasa más cerca. Camina {0} m hasta {1} para subir.",
            "No bus passes any closer. Walk {0} m to {1} to board.",
            kotlin.math.ceil(plan.caminataBoardMetros).toInt().toString(), plan.board.nombre)
        else -> return
    }
    AvisoResumen(Icons.Filled.DirectionsWalk, texto, OnSurfaceVariant)
}

@Composable
private fun AvisoResumen(icono: ImageVector, texto: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        Icon(icono, null, tint = color, modifier = Modifier.padding(top = 1.dp).size(14.dp))
        Text(texto, style = BodyXs, color = color, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun FilaNegociosRuta(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Filled.LocalOffer, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
        Text(L.t("Buscar negocios en ruta", "Find businesses along the route"), style = BodySm, color = AcentoInterfaz,
            modifier = Modifier.weight(1f))
        Icon(Icons.Filled.ChevronRight, null, tint = AcentoInterfaz, modifier = Modifier.size(16.dp))
    }
}

/// Siempre visible mientras no hay viaje: quien ya subió no espera la pregunta
/// automática. Va dentro de la tarjeta, fuera de su desplazamiento.
@Composable
private fun BotonYaSubi(activo: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(forma)
            .background(if (activo) PrimaryFill else SurfaceContainerHigh, forma)
            .clickable(enabled = activo, role = Role.Button, onClick = onClick)
            .semantics {
                stateDescription = L.t("Empieza «Estoy en un micro» con la línea de esta ruta.",
                    "Starts “I'm on a bus” with this route's line.")
            }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tinta = if (activo) OnPrimaryFill else OnSurfaceVariant
        Icon(Icons.Filled.DirectionsBus, null, tint = tinta, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(L.t("Ya subí al micro", "I'm on the bus"), style = BodySmMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            color = tinta, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun AccionResumen(icono: ImageVector, descripcion: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(44.dp)
            .clip(forma)
            .background(SurfaceContainerLow, forma)
            .clickable(role = Role.Button, onClickLabel = descripcion, onClick = onClick)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center
    ) {
        Icon(icono, null, tint = AcentoInterfaz)
    }
}

/** «Guía de la ruta» (la hoja de detalles de iOS): resumen, pasos y notas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuiaRutaSheet(
    plan: TransitPlanner.Plan,
    categorias: List<TransitPlanner.Categoria>,
    instalada: Boolean,
    comprobando: Boolean,
    puedeConfirmar: Boolean,
    onCerrar: () -> Unit,
    onConfirmar: () -> Unit
) {
    val minutos = max(1, kotlin.math.ceil(plan.viajeEstimadoSeg / 60).toInt())
    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBackground
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterStart)) {
                Text(L.t("Cerrar", "Close"), color = AcentoInterfaz)
            }
            Text(L.t("Guía de la ruta", "Route guide"), style = HeadlineBody, color = OnSurface,
                modifier = Modifier.align(Alignment.Center).semantics { heading() })
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(textoCategorias(categorias), style = BodyXsMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = OnSurfaceVariant)
                Text("~" + L.f("{0} min en total", "{0} min total", minutos.toString()), style = HeadlineMd, color = OnSurface)
                Text(textoTransbordos(plan), style = BodySm, color = OnSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DirectionsWalk, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(textoCaminataSubida(plan), style = BodySm, color = OnSurfaceVariant)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SurfaceContainerLow)) {
                PasoGuia(Icons.Filled.DirectionsWalk, plan.board.nombre)
                DivisorGuia()
                PasoGuia(Icons.Filled.DirectionsBus, L.t("Toma la línea ", "Take line ") + plan.ruta.lineaConLetra,
                    plan.ruta.empresa + " · " + plan.ruta.precioTexto, plan.ruta.color)
                plan.transbordo?.let { t ->
                    DivisorGuia()
                    PasoGuia(Icons.Filled.Place, L.t("Baja en ", "Get off at ") + plan.firstAlight.nombre)
                    DivisorGuia()
                    PasoGuia(Icons.Filled.DirectionsWalk, L.t("Camina ", "Walk ") + "${kotlin.math.ceil(t.caminataMetros).toInt()} m", t.board.nombre)
                    DivisorGuia()
                    PasoGuia(Icons.Filled.DirectionsBus, L.t("Luego toma ", "Then take ") + t.ruta.lineaConLetra,
                        t.ruta.empresa + " · " + t.ruta.precioTexto, t.ruta.color)
                }
                DivisorGuia()
                PasoGuia(Icons.Filled.Place, L.t("Baja en ", "Get off at ") + plan.alight.nombre)
                DivisorGuia()
                PasoGuia(Icons.Filled.Flag, L.f("Luego camina {0} m hasta tu destino.", "Then walk {0} m to your destination.",
                    kotlin.math.ceil(plan.caminataDestinoMetros).toInt().toString()))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val nota = BodySm
                if (plan.transbordo != null) Text(L.t("El tiempo incluye una espera estimada para el segundo micro.",
                    "Time includes an estimated wait for the second bus."), style = nota, color = OnSurfaceVariant)
                if (plan.ruta.headwayMin > 0) {
                    Text(L.f("Incluye ~{0} min de espera del primer micro.", "Includes ~{0} min waiting for the first bus.",
                        kotlin.math.ceil(plan.esperaSubidaSeg / 60).toInt().toString()), style = nota, color = OnSurfaceVariant)
                } else {
                    Text(L.t("Espera del primer micro no disponible.", "First bus waiting time unavailable."), style = nota, color = OnSurfaceVariant)
                }
                if (!instalada) Text(L.t("Vista previa con caminatas aproximadas.", "Preview with approximate walks."), style = nota, color = OnSurfaceVariant)
                else if (plan.caminataAproximada) Text(L.t("Caminata estimada en línea recta", "Walking legs estimated as straight lines"),
                    style = nota, color = OnSurfaceVariant)
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                if (comprobando) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.heightIn(min = 56.dp).semantics(mergeDescendants = true) { }) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = OnSurfaceVariant)
                        Text(L.t("Comprobando caminatas…", "Checking walks…"), style = BodySm, color = OnSurface)
                    }
                } else if (instalada && puedeConfirmar) {
                    InvitacionConfirmarViaje(onConfirmar)
                }
            }
        }
    }
}

@Composable
private fun DivisorGuia() = HorizontalDivider(Modifier.padding(start = 56.dp), color = OutlineVariant.copy(alpha = .5f))

@Composable
private fun PasoGuia(icono: ImageVector, titulo: String, detalle: String? = null, color: Color = AcentoInterfaz) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = color, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(titulo, style = BodyMdMedium, color = OnSurface)
            detalle?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        }
    }
}

/** «¿Ya subiste? Confirma tu línea»: cierra la guía y pregunta por la línea. */
@Composable
private fun InvitacionConfirmarViaje(onClick: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(forma)
            .background(SurfaceContainerLow, forma)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = L.t("¿Ya subiste? Confirma tu línea", "Already on board? Confirm your line")
            }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.DirectionsBus, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(L.t("¿Ya subiste?", "Already on board?"), style = BodySmMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = OnSurface)
            Text(L.t("Confirma tu línea", "Confirm your line"), style = BodyXs, color = OnSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

//----Popup de detalle del bus (puerto del BusDetailPopup de iOS)----
@Composable
private fun BusDetailPopup(
    bus: BusAnimado,
    onClose: () -> Unit,
    onVerMicro: (() -> Unit)?,
    onVerRuta: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(10.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(AppSurface)
            .border(1.dp, OutlineVariant.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .72f).dp)
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Ícono circular con el color de la línea (fondo tintado al 18%).
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bus.color).padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                val clara = bus.color.red * .299f + bus.color.green * .587f + bus.color.blue * .114f > .55f
                Text(bus.linea, style = HeadlineSm, color = if (clara) Color.Black else Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(bus.empresa.ifBlank { L.t("Línea", "Line") + " ${bus.linea}" }, style = HeadlineSm, color = OnSurface,
                    modifier = recordarFocoDeTitulo(bus.id))
                Text(
                    if (bus.variante.isBlank()) bus.tipo else "${bus.tipo} · ${bus.ramalTexto}",
                    style = BodySm, color = OnSurfaceVariant
                )
                // Solo para vehiculos REALES: aclarar que la llegada es una
                // estimacion (o por que no hay) — texto del BusDetailPopup iOS.
                if (bus.fuente == FuenteFlota.REAL) {
                    Text(
                        if (bus.minutosLlegada == null)
                            L.t(
                                "Llegada no disponible: faltan datos suficientes del vehículo.",
                                "Arrival unavailable: not enough vehicle data."
                            )
                        else
                            L.t(
                                "Llegada aproximada al punto consultado de la ruta. Puede variar por tráfico y paradas.",
                                "Estimated arrival to the point on the route. May vary with traffic and stops."
                            ),
                        style = BodyXs, color = OnSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Filled.Close, L.t("Cerrar detalle del micro", "Close bus details"), tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(color = SurfaceContainerLow, shape = RoundedCornerShape(12.dp)) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
                Text(L.t("Llegada", "Arrival"), style = BodyMdMedium, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                Text(bus.etiquetaLlegada, style = BodyMdMedium, color = OnSurface)
            }
        }

        Spacer(Modifier.height(12.dp))
        val vehicleId = bus.idParaReportarOcupacion
        if (vehicleId != null) {
            key(vehicleId) { BusOccupancyPanel(vehicleId = vehicleId) }
        } else {
            val ocupacion = bus.ocupacionRecibida
            Surface(color = SurfaceContainerLow, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Groups, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
                    Text(L.t("Ocupación", "Occupancy"), style = BodyMdMedium, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    Text(ocupacion?.etiqueta() ?: L.t("Sin datos", "No data"), style = BodyMdMedium,
                        color = when (ocupacion) {
                            OccupancyService.EstadoOcupacion.LLENO -> AppError
                            null -> OnSurfaceVariant
                            else -> OnSurface
                        })
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // CTA con el color del bus: abre el detalle de ESA línea en Rutas.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onVerMicro != null) {
                OutlinedButton(onClick = onVerMicro, modifier = Modifier.weight(1f)) { Text(L.t("Ver micro", "View bus")) }
            }
            Button(onClick = onVerRuta, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)) {
                Text(L.t("Ver ruta completa", "View full route"))
            }
        }
    }
}

//----Panel de ocupacion del bus (puerto del BusOccupancyPanel.swift)----
@Composable
private fun BusOccupancyPanel(vehicleId: String) {
    // El servicio vive y muere con el panel (onAppear/onDisappear del iOS):
    // una conexion MQTT propia, apagada al cerrar el popup.
    val config = remember(com.example.rutautpnative.data.conexion.ConexionInstalacionStore.revision) { MQTTConfiguration.paraReportes() }
    val contexto = LocalContext.current.applicationContext
    val servicio = remember(config, contexto) { config?.let { OccupancyService(it, contexto) } }

    DisposableEffect(servicio) {
        servicio?.start()
        onDispose { servicio?.stop() }
    }

    val listo by (servicio?.listo ?: remember { MutableStateFlow(false) }).collectAsState()
    val lecturas by (servicio?.lecturas ?: remember { MutableStateFlow(emptyMap<String, OccupancyService.LecturaOcupacion>()) }).collectAsState()
    val enviando by (servicio?.enviando ?: remember { MutableStateFlow(false) }).collectAsState()
    val resultado by (servicio?.resultado ?: remember { MutableStateFlow<String?>(null) }).collectAsState()

    val lectura = lecturas[vehicleId]
    var estadoPendiente by remember { mutableStateOf<OccupancyService.EstadoOcupacion?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceContainerLow)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Groups, null, tint = OnSurface, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(L.t("Ocupación", "Occupancy"), style = BodyMdMedium, color = OnSurface, modifier = Modifier.weight(1f))
            Text(
                when {
                    lectura?.estado != null -> lectura.estado.etiqueta()
                    !listo -> L.t("No disponible", "Unavailable")
                    else -> L.t("Sin confirmar", "Unconfirmed")
                },
                style = BodyXs,
                color = if (lectura?.estado == OccupancyService.EstadoOcupacion.LLENO) NaranjaAdvertencia
                else OnSurfaceVariant
            )
        }
        lectura?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                L.f("{0} cuentas coinciden", "{0} accounts agree", (it.confirmaciones).toString()) +
                    " · " + L.t("vence", "expires") + " ${it.venceTexto}",
                style = BodyXs, color = OnSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { estadoPendiente = OccupancyService.EstadoOcupacion.VACIO },
                enabled = config?.puedeContribuir == true && listo && !enviando,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.Person, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(L.t("Vacío", "Empty"), style = BodySm)
            }
            OutlinedButton(
                onClick = { estadoPendiente = OccupancyService.EstadoOcupacion.LLENO },
                enabled = config?.puedeContribuir == true && listo && !enviando,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.Groups, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(L.t("Lleno", "Full"), style = BodySm)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            when {
                enviando -> L.t("Esperando confirmación…", "Waiting for confirmation…")
                resultado != null -> resultado ?: ""
                listo -> L.t(
                    "Reporta solo si estás a bordo: se necesitan dos cuentas que coincidan; los reportes duran 3 minutos.",
                    "Report only if you're onboard: two matching accounts are needed; reports last 3 minutes."
                )
                else -> L.t(
                    "No hay conexión con la ocupación en este momento.",
                    "No connection with occupancy right now."
                )
            },
            style = BodyXs, color = OnSurfaceVariant
        )
    }

    // Confirmación antes de reportar (evita toques accidentales, como el iOS).
    estadoPendiente?.let { estado ->
        AlertDialog(
            onDismissRequest = { estadoPendiente = null },
            title = { Text(L.t("Confirmar ocupación", "Confirm occupancy")) },
            text = {
                Text(
                    L.f("¿Estás en este bus y confirmas que está {0}?", "Are you on this bus and do you confirm it's {0}?", (estado.etiqueta().lowercase()).toString()
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    com.example.rutautpnative.ui.components.AppHaptics.exito()
                    servicio?.reportar(vehicleId, estado)
                    estadoPendiente = null
                }) {
                    Text(L.t("Sí, reportar", "Yes, report"))
                }
            },
            dismissButton = {
                TextButton(onClick = { estadoPendiente = null }) {
                    Text(L.t("Cancelar", "Cancel"))
                }
            }
        )
    }
}

private fun OccupancyService.EstadoOcupacion.etiqueta(): String = when (this) {
    OccupancyService.EstadoOcupacion.VACIO -> L.t("Vacío", "Empty")
    OccupancyService.EstadoOcupacion.CON_ESPACIO -> L.t("Con espacio", "Room available")
    OccupancyService.EstadoOcupacion.LLENO -> L.t("Lleno", "Full")
}

// Card de línea del panel inferior (puerto del BusCard de iOS): línea,
// empresa, cápsula de llegada y "tipo • ramal". Tap â†’ popup del bus.
@Composable
internal fun BusCard(bus: BusAnimado, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = AppSurface.copy(alpha = 0.85f)),
        elevation = CardDefaults.cardElevation(4.dp),
        modifier = Modifier.width(228.dp).heightIn(min = 84.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { onClick() }
    ) {
        Box {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(L.t("LÍNEA", "LINE") + " ${bus.linea}", style = LabelCapsMd, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
                    bus.ocupacionRecibida?.let { ocupacion ->
                        val color = if (ocupacion == OccupancyService.EstadoOcupacion.LLENO) AppError else OnSurfaceVariant
                        val titulo = ocupacion.etiqueta()
                        Icon(Icons.Filled.Groups, null, tint = color, modifier = Modifier.size(15.dp))
                        Text(titulo, style = BodyXs, color = color, modifier = Modifier.semantics {
                            contentDescription = L.t("Ocupación", "Occupancy") + ", " + titulo
                        })
                    }
                }
                Text(bus.empresa, style = BodyMdMedium, color = OnSurface, maxLines = 2)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (bus.color == AppPrimary) PrimaryContainer else SecondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(bus.etiquetaLlegada, style = LabelCapsMd, color = if (bus.color == AppPrimary) OnPrimaryContainer else OnSecondaryContainer)
                    }
                    Text(
                        "${bus.tipo} • ${bus.ramalTexto}",
                        style = BodyXs, color = OnSurfaceVariant, maxLines = 2
                    )
                }
            }
            Box(modifier = Modifier.width(4.dp).height(44.dp).clip(RoundedCornerShape(2.dp)).background(bus.color).align(Alignment.CenterStart))
        }
    }
}

// Panel de reporte: unificado en ui/components/ReportarIncidenteSheet.kt (L10).
// Etiqueta del tipo de reporte: unificada en TipoReporte.etiqueta (Models.kt).

/// Dibuja el punto GPS encima de los marcadores. La posición se calcula en la
/// fase de diseño, así que mover, acercar o alejar el mapa solo lo recoloca.
/// Fuera del área visible se oculta.
@Composable
private fun MarcadorUsuarioProyectado(camara: com.google.maps.android.compose.CameraPositionState, posicion: LatLng, modifier: Modifier) {
    val etiqueta = L.t("Mi ubicación", "My location")
    Box(modifier) {
        Box(
            Modifier
                .semantics { contentDescription = etiqueta }
                .layout { medible, restricciones ->
                    val pieza = medible.measure(restricciones.copy(minWidth = 0, minHeight = 0))
                    layout(0, 0) {
                        camara.position // se vuelve a colocar con cada movimiento de la cámara
                        val punto = camara.projection?.toScreenLocation(posicion)
                        if (punto != null && punto.x in 0..restricciones.maxWidth && punto.y in 0..restricciones.maxHeight)
                            pieza.place(punto.x - pieza.width / 2, punto.y - pieza.height / 2)
                    }
                }
        ) { PulsingUserMarker() }
    }
}
