package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.animarCamara
import com.example.rutautpnative.ui.components.TemaMapa
import com.example.rutautpnative.ui.components.mapaDespuesDeControles
import com.example.rutautpnative.ui.components.ordenAccesiblePantalla

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.directions.DirectionsService
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.ParaderoGTFS
import com.example.rutautpnative.data.gtfs.ParaderosIluminados
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.data.ubicacion.UbicacionUnaVez
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.mapa.MarcadorUTP
import com.example.rutautpnative.ui.theme.*
import com.example.rutautpnative.data.ubicacion.LocationService
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// Color de la ruta a pie: usa el adaptativo Secondary (oscuro/claro segun el
// tema activo de la app).
private val ColorCaminata = Secondary

//----Paraderos iluminados (pantalla)----
// Mapa + búsqueda/filtro de radio + "cerca de mí" + carrusel + distancia real a pie.
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ParaderosIluminadosScreen(rutas: List<RutaGTFS>, router: com.example.rutautpnative.navigation.AppRouter? = null, onCerrar: () -> Unit) {
    val context = LocalContext.current

    var ubicacionUsuario by remember { mutableStateOf<LatLng?>(null) }
    var locating by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }

    val anchor = ubicacionUsuario ?: TransporteApp.referenciaInicio

    var query by remember { mutableStateOf("") }
    var radioMetros by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var seleccionarCercano by remember { mutableStateOf(false) }
    val catalogo by produceState<ParaderosIluminados.Catalogo?>(null, rutas, anchor) {
        value = withContext(Dispatchers.Default) { ParaderosIluminados.Catalogo(rutas, anchor) }
    }
    val resultados by produceState<List<ParaderoGTFS>?>(null, catalogo, query, radioMetros) {
        val actual = catalogo ?: return@produceState
        val texto = query
        val radio = radioMetros
        val filtrados = withContext(Dispatchers.Default) { actual.visibles(texto, radio) }
        value = filtrados
        if (seleccionarCercano) {
            selectedId = filtrados.firstOrNull()?.id
            seleccionarCercano = false
        } else if (filtrados.none { it.id == selectedId }) {
            selectedId = null
        }
    }
    val paraderosVisibles = resultados.orEmpty()
    val elegido = paraderosVisibles.firstOrNull { it.id == selectedId }
    // Suscripcion REACTIVA a LugaresStore (antes: snapshot unico con cargar()
    // que podia pisar lugares guardados por el usuario en la pestaña Guardado
    // mientras esta pantalla estaba abierta).
    val guardados by remember { LugaresStore.observar() }.collectAsState(initial = emptyList())

    // Caminata a pie (Directions API)
    var walkingLine by remember { mutableStateOf<List<LatLng>?>(null) }
    var walkingDistance by remember { mutableStateOf<Int?>(null) }
    var walkingMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(anchor, 13f)
    }
    val pagerState = rememberPagerState(pageCount = { maxOf(1, paraderosVisibles.size) })

    fun limpiarFiltro() {
        query = ""
        radioMetros = 0
        selectedId = null
        scope.launch { pagerState.scrollToPage(0) }
    }

    fun localizar() {
        UbicacionUnaVez.solicitar(context, scope, timeoutMs = 12_000) { punto ->
            if (punto != null) {
                if (ubicacionUsuario == punto) selectedId = paraderosVisibles.firstOrNull()?.id
                else {
                    seleccionarCercano = true
                    ubicacionUsuario = punto
                }
            } else {
                locationMessage = L.t("No recibimos señal GPS. Inténtalo de nuevo.", "We couldn't get a GPS signal. Try again.")
            }
            locating = false
        }
    }

    fun alternarGuardado(paradero: ParaderoGTFS) {
        // Opera sobre el ULTIMO estado del Flow reactivo (no sobre un
        // snapshot que puede estar obsoleto). El Flow se actualiza solo
        // tras persistir, asi que el bookmark refleja el estado real.
        val actuales = guardados
        val existente = actuales.firstOrNull { g ->
            g.coincideCon(paradero.nombre, paradero.lat, paradero.lon)
        }
        val nueva = when {
            existente == null -> actuales + LugarGuardado(
                nombre = paradero.nombre,
                direccion = "Trujillo",
                categoria = CategoriaLugar.PARADERO,
                paraderoID = paradero.id,
                lat = paradero.lat,
                lon = paradero.lon
            )
            existente.esFijo -> actuales
            else -> actuales.filter { it.id != existente.id }
        }
        scope.launch { LugaresStore.guardar(nueva) }
    }

    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permisos ->
        LocationService.refrescarEstadoAutorizacion()
        if (permisos.values.any { it }) localizar()
        else {
            locating = false
            locationMessage = L.t("Activa Ubicación en Ajustes para calcular distancias desde tu posición.", "Enable Location in Settings to calculate distances from your position.")
        }
    }

    LaunchedEffect(paraderosVisibles) {
        if (paraderosVisibles.isNotEmpty()) {
            pagerState.scrollToPage(paraderosVisibles.indexOfFirst { it.id == selectedId }.coerceAtLeast(0))
        }
    }

    // Al cambiar de paradero o referencia se cancela la caminata anterior.
    LaunchedEffect(elegido, anchor) {
        walkingMessage = null
        walkingLine = null
        walkingDistance = null
        val paradero = elegido ?: return@LaunchedEffect
        val idx = paraderosVisibles.indexOfFirst { it.id == paradero.id }
        if (idx >= 0 && pagerState.currentPage != idx) pagerState.animateScrollToPage(idx)
        val destino = paradero.coordinate
        when (val resultado = DirectionsService.rutaPeatonal(origen = anchor, destino = destino)) {
            is DirectionsService.Resultado.Exito -> {
                walkingLine = resultado.puntos
                walkingDistance = resultado.distanciaMetros
                val bounds = LatLngBounds.Builder().apply {
                    resultado.puntos.forEach { include(it) }
                    include(anchor)
                }.build()
                cameraState.animarCamara(CameraUpdateFactory.newLatLngBounds(bounds, 120))
            }
            else -> {
                // La ubicación y la distancia directa siguen disponibles sin Directions.
                if (resultado != DirectionsService.Resultado.SinConfiguracion) {
                    walkingMessage = L.t("No se pudo calcular la caminata. Revisa tu conexión.", "Couldn't calculate the walking route. Check your connection.")
                }
                cameraState.animarCamara(CameraUpdateFactory.newLatLngZoom(destino, 16f))
            }
        }
    }

    LaunchedEffect(pagerState, paraderosVisibles) {
        snapshotFlow { pagerState.settledPage }
            .drop(1) // ignora la página inicial para no auto-seleccionar al abrir
            .collect { page ->
                paraderosVisibles.getOrNull(page)?.let { p ->
                    if (p.id != selectedId) selectedId = p.id
                }
            }
    }

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().ordenAccesiblePantalla().background(AppBackground)) {
            GoogleMap(
                modifier = Modifier.fillMaxSize().mapaDespuesDeControles(),
                cameraPositionState = cameraState,
                uiSettings = MapUiSettings(
                    compassEnabled = false,
                    mapToolbarEnabled = false,
                    zoomControlsEnabled = false,
                    myLocationButtonEnabled = false
                )
            ) {
                TemaMapa()
                MarkerComposable(
                    keys = arrayOf<Any>(ubicacionUsuario != null),
                    state = remember(anchor) { MarkerState(position = anchor) },
                    title = when {
                        ubicacionUsuario != null -> L.t("Mi ubicación", "My location")
                        TransporteApp.utpComoReferencia -> "UTP Trujillo"
                        else -> TransporteApp.sedeVisible?.nombre ?: "Trujillo"
                    }
                ) {
                    if (ubicacionUsuario != null) {
                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(Color(0xFF1A73E8)))
                    } else if (TransporteApp.utpComoReferencia) {
                        MarcadorUTP()
                    } else {
                        Icon(Icons.Filled.Place, null, tint = AppPrimary, modifier = Modifier.size(32.dp))
                    }
                }
                paraderosVisibles.forEach { paradero ->
                    key(paradero.id) {
                        val seleccionado = paradero.id == selectedId
                        val esGuardado = guardados.any { g ->
                            g.coincideCon(paradero.nombre, paradero.lat, paradero.lon)
                        }
                        MarkerComposable(
                            keys = arrayOf<Any>(seleccionado, esGuardado),
                            state = remember(paradero) { MarkerState(position = paradero.coordinate) },
                            title = paradero.nombre,
                            onClick = { _ -> selectedId = paradero.id; true }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (seleccionado) 40.dp else 30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            seleccionado -> AppPrimary
                                            esGuardado -> Tertiary
                                            else -> SecondaryContainer
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (esGuardado) Icons.Filled.Bookmark else Icons.Filled.DirectionsBus,
                                    null,
                                    tint = if (seleccionado || esGuardado) Color.White else OnSecondaryContainer,
                                    modifier = Modifier.size(if (seleccionado) 20.dp else 16.dp)
                                )
                            }
                        }
                    }
                }
                // Línea de la ruta a pie calculada
                walkingLine?.let { linea ->
                    if (linea.size >= 2) {
                        // Estilo punteado con guiones para distinguir de la ruta de bus
                        Polyline(
                            points = linea,
                            color = ColorCaminata,
                            width = 4f,
                            pattern = listOf(Dash(20f), Gap(12f))
                        )
                    }
                }
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).clip(CircleShape).background(AppSurface.copy(alpha = 0.92f)).clickable { onCerrar() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = OnSurface, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(L.t("Explora paraderos", "Explore bus stops"), style = HeadlineBody, color = OnSurface)
                    Text(L.t("Tu próxima parada, más cerca", "Your next stop, closer"), style = BodySm, color = OnSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AppSurface.copy(alpha = 0.92f))
                        .clickable {
                            if (!locating) {
                                locationMessage = null
                                locating = true
                                LocationService.refrescarEstadoAutorizacion()
                                if (LocationService.estaAutorizado) localizar()
                                else permiso.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (locating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AppPrimary)
                    } else {
                        Icon(Icons.Filled.MyLocation, null, tint = OnSurface, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Panel inferior
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(AppSurface.copy(alpha = 0.97f))
                    .navigationBarsPadding()
                    .padding(vertical = 12.dp)
            ) {
                Column {
                    // Campo de búsqueda
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(L.t("Busca una avenida o paradero", "Search an avenue or bus stop"), style = BodySm, color = OnSurfaceVariant) },
                        leadingIcon = { Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { limpiarFiltro() }) {
                                    Icon(Icons.Filled.Close, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    // Control de radio
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    ) {
                        listOf(0 to "Todos", 1000 to "1 km", 3000 to "3 km").forEachIndexed { index, (metros, etiqueta) ->
                            val etiquetaMostrada = if (metros == 0) L.t("Todos", "All") else etiqueta
                            SegmentedButton(
                                selected = radioMetros == metros,
                                onClick = { radioMetros = metros },
                                shape = SegmentedButtonDefaults.itemShape(index, count = 3),
                                label = { Text(etiquetaMostrada, style = BodySm) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // Fila estado
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(L.t("PARADEROS", "BUS STOPS"), style = LabelCapsMd, color = OnSurface)
                        Spacer(Modifier.width(6.dp))
                        Text("${paraderosVisibles.size}", style = LabelCapsMd, color = OnSurface,
                            modifier = Modifier.clip(CircleShape).background(AcentoInterfaz.copy(alpha = .12f)).padding(horizontal = 8.dp, vertical = 4.dp))
                        Spacer(Modifier.width(8.dp))
                        // Referencia de las distancias, con las mismas frases de iOS.
                        Text(
                            when {
                                ubicacionUsuario != null -> L.t("Cerca de ti", "Near you")
                                TransporteApp.utpComoReferencia -> L.t("Desde el campus UTP", "From the UTP campus")
                                TransporteApp.sedeVisible == null -> L.t("Desde el centro", "From downtown")
                                else -> L.t("Desde tu sede", "From your workplace")
                            },
                            style = BodyXs, color = OnSurfaceVariant, maxLines = 1
                        )
                        Spacer(Modifier.weight(1f))
                        // Botón de guardar el paradero actualmente seleccionado
                        if (elegido != null) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(TertiaryContainer)
                                    .clickable {
                                        alternarGuardado(elegido)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                val yaGuardado = guardados.any { g ->
                                    g.coincideCon(elegido.nombre, elegido.lat, elegido.lon)
                                }
                                Icon(
                                    if (yaGuardado) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    null,
                                    tint = OnTertiaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    locationMessage?.let { mensaje ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            mensaje,
                            style = BodyXs, color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    walkingMessage?.let { mensaje ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            mensaje,
                            style = BodyXs, color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (resultados == null) {
                        Text(L.t("Cargando paraderos…", "Loading stops…"), style = BodyMdMedium, color = OnSurface, modifier = Modifier.padding(20.dp))
                    } else if (paraderosVisibles.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(L.t("No hay paraderos en esta búsqueda", "No stops match this search"), style = BodyMdMedium, color = OnSurface)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { limpiarFiltro() }) {
                                Text(L.t("Ver todos", "See all"), style = BodyMdMedium, color = AppPrimary)
                            }
                        }
                    } else {
                        HorizontalPager(state = pagerState, modifier = Modifier.height(130.dp)) { page ->
                            paraderosVisibles.getOrNull(page)?.let { paradero ->
                                // El carrusel solo resuelve líneas para las tarjetas que compone.
                                val lineas by key(paradero.id) {
                                    produceState<List<String>>(emptyList(), paradero, rutas) {
                                        value = withContext(Dispatchers.Default) { lineasDe(paradero, rutas) }
                                    }
                                }
                                val caminata = walkingDistance.takeIf { paradero.id == selectedId }
                                ParaderoCard(
                                    paradero = paradero,
                                    distancia = caminata ?: (catalogo?.distancias?.get(paradero.id)
                                        ?: GTFSRepository.distanciaMetros(anchor, paradero.coordinate)).roundToInt(),
                                    enLineaRecta = caminata == null,
                                    lineas = lineas,
                                    seleccionado = paradero.id == selectedId,
                                    esGuardado = guardados.any { g -> g.coincideCon(paradero.nombre, paradero.lat, paradero.lon) },
                                    onClick = { selectedId = paradero.id },
                                    onGuardar = { alternarGuardado(paradero) },
                                    onVerLineas = if (router != null) {
                                        {
                                            router.lugarCercanoPendiente = com.example.rutautpnative.navigation.DestinoPendiente(
                                                paradero.nombre,
                                                paradero.lat,
                                                paradero.lon
                                            )
                                            router.navigate(com.example.rutautpnative.navigation.AppScreen.Rutas)
                                        }
                                    } else null,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(L.t("Iluminación y vigilancia sin verificar", "Lighting and surveillance not verified"), style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}

private fun lineasDe(paradero: ParaderoGTFS, rutas: List<RutaGTFS>): List<String> {
    val punto = paradero.coordinate
    return rutas.filter { ruta ->
        ruta.paraderos.any { p ->
            p.id == paradero.id ||
                (abs(p.lat - paradero.lat) < 0.0002 && GTFSRepository.distanciaMetros(p.coordinate, punto) < 20.0)
        }
    }.map { it.linea }.distinct()
}

@Composable
private fun ParaderoCard(
    paradero: ParaderoGTFS,
    distancia: Int,
    enLineaRecta: Boolean,
    lineas: List<String>,
    seleccionado: Boolean,
    esGuardado: Boolean,
    onClick: () -> Unit,
    onGuardar: () -> Unit,
    onVerLineas: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        // Al seleccionar, un tinte sutil de fondo (no el rojo PrimaryContainer
        // que hacia ilegible el "Ver lineas" y los chips).
        colors = CardDefaults.cardColors(
            containerColor = if (seleccionado) SecondaryContainer else SurfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(paradero.nombre, style = BodyMdMedium, color = OnSurface, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(if (enLineaRecta) L.f("{0} m en línea recta", "{0} m straight-line distance", distancia.toString()) else "$distancia m",
                    style = BodySm, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                // Chips de lineas: estilo plano SIN monospace ni letterSpacing
                // (LabelCapsSm con 2.4sp de spacing + JetBrainsMono desbordaba
                // los chips y apilaba los digitos / cortaba el "+N").
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    lineas.take(3).forEach { linea ->
                        Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(PrimaryContainer).padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                linea,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                ),
                                color = OnPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                    if (lineas.size > 3) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceContainerHigh).padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                "+${lineas.size - 3}",
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                ),
                                color = OnSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column {
                IconButton(onClick = { onGuardar() }) {
                    Icon(
                        if (esGuardado) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        null,
                        tint = if (esGuardado) Tertiary else OnSurfaceVariant
                    )
                }
                // "Ver lineas": abre Rutas filtrando por cercania a este paradero.
                // Color secundario (azul) para que se distinga del bookmark y
                // sea legible sobre el tinte de seleccion.
                if (onVerLineas != null) {
                    TextButton(onClick = onVerLineas, modifier = Modifier.padding(0.dp)) {
                        Text(L.t("Ver líneas", "See lines"), style = LabelCapsSm, color = Secondary)
                    }
                }
            }
        }
    }
}
