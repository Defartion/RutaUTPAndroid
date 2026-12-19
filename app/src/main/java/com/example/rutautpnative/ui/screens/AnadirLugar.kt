package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.animarCamara
import com.example.rutautpnative.ui.components.TemaMapa
import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.geo.Geocodificacion
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.ubicacion.LocationService
import com.example.rutautpnative.data.ubicacion.UbicacionUnaVez
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Categorías en el orden de iOS (CategoriaLugar.allCases). */
private val ordenCategorias = listOf(
    CategoriaLugar.UNIVERSIDAD, CategoriaLugar.HOGAR, CategoriaLugar.TRABAJO, CategoriaLugar.ESTUDIOS, CategoriaLugar.SALUD,
    CategoriaLugar.TIENDA, CategoriaLugar.MERCADO, CategoriaLugar.CENTRO_COMERCIAL, CategoriaLugar.RESTAURANTE,
    CategoriaLugar.CAFETERIA, CategoriaLugar.PARQUE, CategoriaLugar.GIMNASIO, CategoriaLugar.PLAZA, CategoriaLugar.PLAYA,
    CategoriaLugar.PARADERO, CategoriaLugar.PERSONALIZADO, CategoriaLugar.OTRO)

private val centroTrujillo = LatLng(-8.1090, -79.0270)

/** Icono de lugar: categorías (menos Personalizado) y luego los personalizados, como IconoLugar.opciones de iOS. */
private val opcionesIcono: List<Pair<String, ImageVector>> =
    ordenCategorias.filter { it != CategoriaLugar.PERSONALIZADO }.map { it.icono to iconoParaCategoria(it) } + iconosPersonalizadosLugar

/**
 * «Añadir lugar» de iOS: nombre con el icono elegido, mapa dentro del formulario
 * (tocar el mapa escribe la dirección y escribir la dirección coloca el punto),
 * categoría en cuadrícula, iconos personalizados y botón fijo para guardar.
 * Android además permite editar un lugar ya guardado (`inicial`).
 */
@Composable
internal fun AddLugarSheet(onSave: (LugarGuardado) -> Unit, onDismiss: () -> Unit, inicial: LugarGuardado? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val foco = LocalFocusManager.current

    var nombre by remember { mutableStateOf(inicial?.nombre.orEmpty()) }
    var direccion by remember { mutableStateOf(inicial?.direccion.orEmpty()) }
    var categoria by remember { mutableStateOf(inicial?.categoria ?: CategoriaLugar.OTRO) }
    var iconoPersonalizado by remember { mutableStateOf(inicial?.iconoPersonalizado) }
    val frecuente = inicial?.esFrecuente ?: false
    var coordenada by remember { mutableStateOf(inicial?.let { l -> l.lat?.let { la -> l.lon?.let { lo -> LatLng(la, lo) } } }) }
    // Dirección que corresponde a la coordenada actual: solo se guarda si coinciden.
    var direccionValidada by remember { mutableStateOf(if (coordenada != null) direccion else null) }
    var buscando by remember { mutableStateOf(false) }
    var noEncontrada by remember { mutableStateOf(false) }
    var tarea by remember { mutableStateOf<Job?>(null) }
    var recentrar by remember { mutableIntStateOf(0) }
    var expandido by remember { mutableStateOf(false) }

    val iconoElegido = if (categoria == CategoriaLugar.PERSONALIZADO)
        iconoLugarPorId(iconoPersonalizado) ?: iconoParaCategoria(categoria) else iconoParaCategoria(categoria)

    fun cancelarBusqueda() { tarea?.cancel(); tarea = null; buscando = false }

    fun programarGeocodificacion(texto: String) {
        cancelarBusqueda()
        noEncontrada = false
        coordenada = null
        direccionValidada = null
        val t = texto.trim()
        if (t.length < 5) return
        buscando = true
        tarea = scope.launch {
            delay(700)
            val punto = Geocodificacion.coordenadaDe("$t, Trujillo, Perú", context)
            if (direccion != texto) return@launch
            buscando = false
            if (punto != null) { coordenada = punto; direccionValidada = texto; recentrar++ }
            else noEncontrada = true
        }
    }

    // Tocar el mapa: coloca el punto y escribe la calle, salvo que la persona edite antes.
    fun elegirEnMapa(punto: LatLng) {
        foco.clearFocus()
        AppHaptics.impacto()
        cancelarBusqueda()
        noEncontrada = false
        coordenada = punto
        direccionValidada = direccion
        val textoAlTocar = direccion
        buscando = true
        tarea = scope.launch {
            val calle = Geocodificacion.direccionDe(punto, context)
            buscando = false
            if (direccion == textoAlTocar) {
                // Asignar aquí no vuelve a geocodificar: solo lo hace lo que escribe la persona.
                val nueva = calle ?: L.t("Punto en el mapa", "Picked spot")
                direccion = nueva
                direccionValidada = nueva
            }
        }
    }

    val puedeGuardar = nombre.isNotBlank() && coordenada != null && direccionValidada == direccion && !buscando

    Dialog(onDismissRequest = { cancelarBusqueda(); onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = AppBackground) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                // Barra superior: Cancelar · título
                Box(Modifier.fillMaxWidth().background(AppSurface).padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { cancelarBusqueda(); onDismiss() }, modifier = Modifier.align(Alignment.CenterStart)) {
                        Text(L.t("Cancelar", "Cancel"), style = BodyMd, color = AcentoInterfaz)
                    }
                    Text(if (inicial == null) L.t("Añadir lugar", "Add place") else L.t("Editar lugar", "Edit place"), style = HeadlineXs, color = OnSurface,
                        modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo("lugar.formulario")))
                }
                HorizontalDivider(color = OutlineVariant.copy(alpha = .4f))
                var desplazable by remember { mutableStateOf(true) }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState(), enabled = desplazable).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    // Nombre con el icono elegido
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada).padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceContainerLow), contentAlignment = Alignment.Center) {
                            Icon(iconoElegido, null, tint = AcentoInterfaz, modifier = Modifier.size(26.dp))
                        }
                        CampoTexto(L.t("Nombre del lugar", "Place name"), nombre, { nombre = it }, L.t("Ej. Mi casa o mi trabajo", "e.g. My home or workplace"),
                            Modifier.weight(1f), mayusculas = true)
                    }
                    // Ubicación: mapa + dirección + estado
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TituloFormulario(L.t("Ubicación", "Location"))
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada)) {
                            MapaElegirLugar(coordenada, iconoElegido, recentrar, compacto = true,
                                onTocar = ::elegirEnMapa, onExpandir = { foco.clearFocus(); AppHaptics.impacto(); expandido = true },
                                onTocandoMapa = { desplazable = !it },
                                modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)))
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Filled.Place, null, tint = OnSurfaceVariant, modifier = Modifier.padding(top = 22.dp).size(20.dp))
                                    CampoTexto(L.t("Dirección", "Address"), direccion, { direccion = it; programarGeocodificacion(it) },
                                        L.t("Toca el mapa y la dirección se escribe sola", "Tap the map and the address fills in"), Modifier.weight(1f),
                                        descripcion = L.t("Dirección del lugar", "Place address"))
                                    if (buscando) CircularProgressIndicator(Modifier.padding(top = 24.dp).size(18.dp).semantics {
                                        contentDescription = L.t("Buscando dirección", "Looking up address") }, strokeWidth = 2.dp, color = AcentoInterfaz)
                                }
                                EstadoUbicacion(buscando, noEncontrada, coordenada != null)
                            }
                        }
                    }
                    // Categoría
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TituloFormulario(L.t("Categoría", "Category"))
                        ordenCategorias.chunked(2).forEach { par ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                par.forEach { opcion ->
                                    val elegida = categoria == opcion
                                    Row(Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(SuperficieAgrupada)
                                        .border(BorderStroke(1.5.dp, if (elegida) AcentoInterfaz else Color.Transparent), RoundedCornerShape(14.dp))
                                        .clickable(role = Role.RadioButton) { foco.clearFocus(); categoria = opcion; AppHaptics.seleccion() }
                                        .semantics { selected = elegida }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(iconoParaCategoria(opcion), null, tint = if (elegida) AcentoInterfaz else OnSurfaceVariant, modifier = Modifier.size(22.dp))
                                        Text(opcion.etiqueta, style = BodySm, color = OnSurface, modifier = Modifier.weight(1f))
                                        if (elegida) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (par.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (categoria == CategoriaLugar.PERSONALIZADO) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TituloFormulario(L.t("Icono personalizado", "Custom icon"))
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            opcionesIcono.chunked(5).forEach { fila ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    fila.forEach { (id, icono) ->
                                        val elegido = iconoPersonalizado == id
                                        Box(Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                                            .background(if (elegido) PrimaryFill else Color.Transparent)
                                            .clickable(role = Role.RadioButton) { foco.clearFocus(); iconoPersonalizado = id; AppHaptics.seleccion() }
                                            .semantics { contentDescription = nombreIconoLugar(id); selected = elegido }, contentAlignment = Alignment.Center) {
                                            Icon(icono, null, tint = if (elegido) OnPrimaryFill else OnSurface, modifier = Modifier.size(24.dp))
                                            if (elegido) Icon(Icons.Filled.Check, null, tint = OnPrimaryFill,
                                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(10.dp))
                                        }
                                    }
                                    repeat(5 - fila.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
                // Botón fijo
                HorizontalDivider(color = OutlineVariant.copy(alpha = .4f))
                Box(Modifier.fillMaxWidth().background(AppSurface).padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Button(onClick = {
                        com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia("guardado.guardar_lugar") {
                            val p = coordenada
                            if (!puedeGuardar || p == null) return@ejecutarTrasVerSenia
                            AppHaptics.exito()
                            onSave(LugarGuardado(
                                id = inicial?.id ?: java.util.UUID.randomUUID().toString(),
                                esFijo = inicial?.esFijo ?: false,
                                paraderoID = inicial?.paraderoID,
                                iconoPersonalizado = if (categoria == CategoriaLugar.PERSONALIZADO) iconoPersonalizado else null,
                                esFrecuente = frecuente,
                                nombre = nombre.trim(),
                                direccion = direccion.ifBlank { L.t("Sin dirección", "No address") },
                                categoria = categoria,
                                lat = p.latitude, lon = p.longitude))
                        }
                    }, enabled = puedeGuardar, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill,
                            disabledContainerColor = SurfaceContainerHigh, disabledContentColor = OnSurfaceVariant)) {
                        Icon(Icons.Outlined.BookmarkBorder, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                        Text(if (coordenada == null) L.t("Ubica el lugar para guardar", "Pin the place to save") else L.t("Guardar lugar", "Save place"),
                            style = HeadlineSm, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }

    if (expandido) MapaElegirExpandido(coordenada, iconoElegido, onTocar = ::elegirEnMapa, onCerrar = { expandido = false })
}

@Composable
private fun TituloFormulario(texto: String) {
    Text(texto, style = HeadlineSm, color = OnSurface, modifier = Modifier.semantics { heading() })
}

/** Campo sin borde con etiqueta pequeña encima, como los TextField .plain de iOS. */
@Composable
private fun CampoTexto(etiqueta: String, valor: String, onCambio: (String) -> Unit, ejemplo: String, modifier: Modifier,
    mayusculas: Boolean = false, descripcion: String = etiqueta) {
    val foco = LocalFocusManager.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(etiqueta, style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
        BasicTextField(valor, onCambio, textStyle = BodyMd.copy(color = OnSurface), cursorBrush = SolidColor(AcentoInterfaz),
            keyboardOptions = KeyboardOptions(capitalization = if (mayusculas) KeyboardCapitalization.Words else KeyboardCapitalization.None,
                autoCorrectEnabled = mayusculas, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }),
            modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp).semantics { contentDescription = descripcion },
            decorationBox = { campo -> Box { if (valor.isEmpty()) Text(ejemplo, style = BodyMd, color = OnSurfaceVariant.copy(alpha = .7f)); campo() } })
    }
}

@Composable
private fun EstadoUbicacion(buscando: Boolean, noEncontrada: Boolean, lista: Boolean) {
    val (icono, texto, color) = when {
        buscando -> Triple(Icons.Filled.Search, L.t("Buscando la dirección…", "Looking up the address…"), OnSurfaceVariant)
        noEncontrada -> Triple(Icons.Filled.Error, L.t("No encontramos esa dirección — toca el mapa para ubicarla tú",
            "We could not find that address — tap the map to place it yourself"), AppError)
        lista -> Triple(Icons.Filled.CheckCircle, L.t("Ubicación lista", "Location ready"), AcentoInterfaz)
        else -> Triple(Icons.Outlined.Info, L.t("Toca el mapa para ubicar el lugar", "Tap the map to place the place"), OnSurfaceVariant)
    }
    Row(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icono, null, tint = color, modifier = Modifier.size(16.dp))
        Text(texto, style = BodyXs, color = color)
    }
}

/**
 * MapaElegirLugar de iOS: un toque coloca el punto. En el formulario (compacto)
 * solo ofrece «Expandir mapa»; a pantalla completa, «Mi ubicación» y «Ver la ciudad».
 * Al abrir intenta centrarse en la persona sin mover el punto elegido.
 */
@OptIn(ExperimentalComposeUiApi::class)
@SuppressLint("ClickableViewAccessibility")
@Composable
private fun MapaElegirLugar(coordenada: LatLng?, icono: ImageVector, recentrar: Int, compacto: Boolean,
    onTocar: (LatLng) -> Unit, onExpandir: () -> Unit = {}, onTocandoMapa: (Boolean) -> Unit = {},
    onAviso: (String?) -> Unit = {}, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(coordenada ?: GTFSRepository.coordenadaUTP, 16f) }
    var huboInteraccion by remember { mutableStateOf(false) }
    var buscandoUbicacion by remember { mutableStateOf(false) }
    val permiso = LocationService.estaAutorizado

    fun mover(punto: LatLng, zoom: Float = 16f) = scope.launch { runCatching { camara.animarCamara(CameraUpdateFactory.newLatLngZoom(punto, zoom)) } }

    fun ubicarme(automatico: Boolean) {
        if (automatico && huboInteraccion) return
        buscandoUbicacion = true
        onAviso(null)
        UbicacionUnaVez.solicitar(context, scope) { punto ->
            buscandoUbicacion = false
            if (punto != null) { if (!automatico || !huboInteraccion) mover(punto) }
            else if (!automatico) onAviso(if (!LocationService.estaAutorizado)
                L.t("Activa la ubicación de la app en Ajustes para centrar el mapa.", "Enable the app's location access in Settings to center the map.")
                else L.t("No pudimos obtener tu ubicación. Vuelve a tocar la flecha.", "We couldn't get your location. Tap the arrow again."))
        }
    }
    // Sin punto elegido, el mapa arranca en la persona (UbicacionMapaLugar.iniciar).
    LaunchedEffect(Unit) { if (coordenada == null && permiso) ubicarme(automatico = true) }
    LaunchedEffect(recentrar) { if (recentrar > 0) coordenada?.let { mover(it) } }
    LaunchedEffect(camara.isMoving, camara.cameraMoveStartedReason) {
        if (camara.isMoving && camara.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) huboInteraccion = true
    }

    Box(modifier) {
        GoogleMap(
            modifier = Modifier.matchParentSize().pointerInteropFilter { evento ->
                when (evento.actionMasked) {
                    MotionEvent.ACTION_DOWN -> onTocandoMapa(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onTocandoMapa(false)
                }
                false
            }.semantics { contentDescription = if (coordenada == null) L.t("Toca el mapa para ubicar el lugar", "Tap the map to place the place")
                else L.t("Ubicación lista", "Location ready") },
            cameraPositionState = camara,
            properties = MapProperties(isMyLocationEnabled = permiso),
            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false, myLocationButtonEnabled = false,
                compassEnabled = !compacto, rotationGesturesEnabled = false, tiltGesturesEnabled = false),
            contentPadding = if (compacto) PaddingValues(0.dp) else PaddingValues(top = 72.dp, bottom = 110.dp),
            onMapClick = { huboInteraccion = true; onTocar(it) }
        ) {
            TemaMapa()
            coordenada?.let { punto ->
                MarkerComposable(punto, icono, state = rememberMarkerState(key = punto.toString(), position = punto), anchor = androidx.compose.ui.geometry.Offset(0.5f, 1f)) {
                    PinLugar(icono)
                }
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(top = if (compacto) 12.dp else 84.dp, end = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(AppSurface.copy(alpha = .95f))) {
            if (compacto) BotonMapa(Icons.Filled.OpenInFull, L.t("Expandir mapa", "Expand map"), onClick = onExpandir)
            else {
                BotonMapa(Icons.Filled.NearMe, L.t("Mi ubicación", "My location"), cargando = buscandoUbicacion,
                    pista = L.t("Centra el mapa sin cambiar el lugar marcado", "Centers the map without changing the marked place")) {
                    huboInteraccion = true; AppHaptics.impacto(); ubicarme(automatico = false)
                }
                HorizontalDivider(Modifier.width(44.dp), color = OutlineVariant.copy(alpha = .4f))
                BotonMapa(Icons.Filled.LocationCity, L.t("Ver la ciudad", "Show city"),
                    pista = L.t("Muestra la mayor parte de Trujillo sin cambiar el lugar marcado", "Shows most of Trujillo without changing the marked place")) {
                    huboInteraccion = true; AppHaptics.impacto()
                    scope.launch { runCatching { camara.animarCamara(CameraUpdateFactory.newLatLngBounds(
                        LatLngBounds(LatLng(centroTrujillo.latitude - .054, centroTrujillo.longitude - .055),
                            LatLng(centroTrujillo.latitude + .054, centroTrujillo.longitude + .055)), 0)) } }
                }
            }
        }
    }
}

@Composable
private fun BotonMapa(icono: ImageVector, descripcion: String, cargando: Boolean = false, pista: String? = null, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clickable(onClickLabel = pista, role = Role.Button, onClick = onClick).semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center) {
        if (cargando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AcentoInterfaz)
        else Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PinLugar(icono: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(AppPrimary).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Box(Modifier.size(width = 3.dp, height = 10.dp).background(AppPrimary))
    }
}

/** MapaElegirExpandido de iOS: el mismo selector a pantalla completa. */
@Composable
private fun MapaElegirExpandido(coordenada: LatLng?, icono: ImageVector, onTocar: (LatLng) -> Unit, onCerrar: () -> Unit) {
    var aviso by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(AppBackground)) {
            MapaElegirLugar(coordenada, icono, 0, compacto = false, onTocar = { aviso = null; onTocar(it) }, onAviso = { aviso = it },
                modifier = Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(RoundedCornerShape(20.dp)).background(AppSurface.copy(alpha = .95f)).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Place, null, tint = OnSurface, modifier = Modifier.size(18.dp))
                    Text(L.t("Elige la ubicación", "Pick the location"), style = BodySmMedium, color = OnSurface,
                        modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo("lugar.mapa")))
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).clip(CircleShape).background(AppSurface.copy(alpha = .95f))
                    .clickable(role = Role.Button, onClick = onCerrar).semantics { contentDescription = L.t("Cerrar", "Close") },
                    contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, null, tint = OnSurface) }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                aviso?.let { Text(it, style = BodySm, color = OnSurface, modifier = Modifier.clip(RoundedCornerShape(14.dp))
                    .background(AppSurface.copy(alpha = .95f)).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
                if (coordenada != null) Button(onClick = onCerrar, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)) {
                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                    Text(L.t("Usar esta ubicación", "Use this location"), style = HeadlineSm)
                }
                else Row(Modifier.clip(RoundedCornerShape(16.dp)).background(AppSurface.copy(alpha = .95f)).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.TouchApp, null, tint = OnSurface, modifier = Modifier.size(18.dp))
                    Text(L.t("Toca el mapa para ubicar el lugar", "Tap the map to pin the location"), style = BodySm, color = OnSurface)
                }
            }
        }
    }
}
