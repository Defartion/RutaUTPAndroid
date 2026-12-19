package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.ConectividadService
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.google.ServiciosGoogle
import com.example.rutautpnative.data.gtfs.IndiceBusquedaRuta.Companion.normalizar
import com.example.rutautpnative.data.places.*
import com.example.rutautpnative.data.places.PlacesService.Sugerencia
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.FilaQuitable
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

private fun Sugerencia.destino() = DestinoReciente(nombre, direccion, lat, lon)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BuscarDestinoSheet(vm: MapaViewModel, onCerrar: () -> Unit) {
    val contexto = LocalContext.current.applicationContext
    val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val foco = LocalFocusManager.current
    val campo = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    var areaHoja by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var areaCampo by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun ocultarTeclado() {
        foco.clearFocus()
        teclado?.hide()
    }
    val lista = rememberLazyListState()
    val arrastrando by lista.interactionSource.collectIsDraggedAsState()
    val red by ConectividadService.estado.collectAsState()
    val manual by ConectividadService.manual.collectAsState()
    val offline = manual || red == ConectividadService.Estado.SIN_CONEXION
    val recientes by HistorialDestinosStore.historial.collectAsState()
    val guardados by remember { LugaresStore.observar() }.collectAsState(initial = emptyList())
    var consulta by remember { mutableStateOf("") }
    var resultados by remember { mutableStateOf<List<Sugerencia>>(emptyList()) }
    var buscando by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var mostrarCredito by remember { mutableStateOf(false) }
    var localesListos by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var confirmarBorrar by remember { mutableStateOf(false) }
    var porQuitar by remember { mutableStateOf<LugarGuardado?>(null) }
    val texto = consulta.trim()
    val conocidos = remember(guardados, vm.destinos) {
        guardados.mapNotNull { lugar ->
            val lat = lugar.lat ?: return@mapNotNull null
            val lon = lugar.lon ?: return@mapNotNull null
            Sugerencia(lugar.nombre, lugar.direccion, lat, lon)
        } + vm.destinos.map { Sugerencia(it.label, "", it.lat, it.lon) }
    }

    fun elegir(destino: DestinoReciente) {
        foco.clearFocus()
        HistorialDestinosStore.guardar(destino)
        vm.seleccionarLugarExterno(destino.nombre, destino.lat, destino.lon)
        onCerrar()
    }

    fun editar(valor: String) {
        if (valor == consulta) return
        consulta = valor
        confirmar = false
        buscando = valor.isNotBlank()
        resultados = emptyList()
        mostrarCredito = false
        localesListos = false
        mensaje = null
    }

    fun buscar() {
        foco.clearFocus()
        if (texto.isNotBlank()) confirmar = true
    }

    LaunchedEffect(Unit) {
        // El foco se solicita con la hoja arriba para que el teclado no cambie
        // sus anclajes a mitad de la animación de apertura.
        snapshotFlow { hoja.currentValue }.first { it == SheetValue.Expanded }
        campo.requestFocus()
    }
    LaunchedEffect(arrastrando) { if (arrastrando) ocultarTeclado() }
    LaunchedEffect(consulta) { lista.scrollToItem(0) }
    LaunchedEffect(consulta, offline, conocidos, recientes) {
        if (texto.isEmpty()) return@LaunchedEffect
        buscando = true
        localesListos = false
        val referencia = vm.userRealCoordinate ?: vm.coordenadaInicio
        val historial = recientes.map { Sugerencia(it.nombre, it.detalle, it.lat, it.lon) }
        val propios = BusquedaLocalDestinos.frecuentes(texto, historial + conocidos)
        resultados = propios
        val remotas = if (!offline && texto.length >= 2 && ServiciosGoogle.claveWeb() != null) async {
            delay(200)
            (PlacesService.buscarSugerencias(texto) as? PlacesService.ResultadoSugerencias.Exito)?.sugerencias.orEmpty()
        } else null
        val paradas = async { BusquedaLocalDestinos.paraderos(texto, referencia) }
        val locales = LugaresTrujillo.cargar(contexto).buscar(texto, referencia)
        val clave = normalizar(texto)
        val (exactos, otros) = propios.partition { normalizar(it.nombre) == clave }
        fun combinar(web: List<Sugerencia>, calles: List<Sugerencia>) {
            val todos = exactos + locales + web + otros + calles
            resultados = todos.distinctBy { it.lat to it.lon }.take(12)
            mostrarCredito = locales.any { it in resultados }
        }
        combinar(emptyList(), emptyList())
        localesListos = resultados.isNotEmpty()
        val calles = paradas.await()
        combinar(emptyList(), calles)
        if (remotas != null) combinar(remotas.await(), calles)
        buscando = false
    }

    // El teclado y la fila Buscar consumen la misma respuesta. Solo se pide
    // geocodificación nativa al enviar una dirección sin coincidencias.
    LaunchedEffect(confirmar, consulta, buscando, offline, resultados, localesListos) {
        if (!confirmar || (buscando && !localesListos)) return@LaunchedEffect
        val primero = resultados.firstOrNull() ?: if (!offline) PlacesService.resolverDireccion(texto) else null
        coroutineContext.ensureActive()
        confirmar = false
        if (primero != null) elegir(primero.destino())
        else mensaje = L.t("No encontramos ese lugar en el área de servicio.", "That place was not found in the service area.")
    }

    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppBackground, sheetState = hoja) {
        Box(Modifier.fillMaxSize()
            .onGloballyPositioned { areaHoja = it }
            .pointerInput(foco, teclado) {
                // Observar sin consumir: tocar una fila o un marcador conserva
                // su acción. El botón de limpiar forma parte del campo.
                awaitEachGesture {
                    val toque = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val contenedor = areaHoja ?: return@awaitEachGesture
                    val entrada = areaCampo ?: return@awaitEachGesture
                    if (contenedor.isAttached && entrada.isAttached &&
                        !contenedor.localBoundingBoxOf(entrada).contains(toque.position)) ocultarTeclado()
                }
            }) {
            Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 18.dp)) {
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(L.t("Buscar destino", "Search destination"), style = BodyMdMedium, color = OnSurface,
                        modifier = Modifier.padding(horizontal = 78.dp))
                    TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterStart)) {
                        Text(L.t("Cerrar", "Close"), color = AcentoInterfaz)
                    }
                }
                TextField(value = consulta, onValueChange = ::editar,
                    modifier = Modifier.fillMaxWidth().focusRequester(campo).onGloballyPositioned { areaCampo = it },
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(focusedContainerColor = SurfaceContainer,
                        unfocusedContainerColor = SurfaceContainer, focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent),
                    placeholder = { Text(L.t("¿A dónde vas hoy?", "Where to today?"), style = BodyMd) },
                    leadingIcon = { Icon(if (offline) Icons.Filled.WifiOff else Icons.Filled.Search, null) },
                    trailingIcon = { if (consulta.isNotEmpty()) IconButton(onClick = { editar("") }) {
                        Icon(Icons.Filled.Cancel, L.t("Limpiar búsqueda", "Clear search"))
                    } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { buscar() }))
                Box(Modifier.fillMaxWidth().height(6.dp), contentAlignment = Alignment.Center) {
                    if (buscando || confirmar) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                }
                mensaje?.let { Text(it, style = BodySm, color = OnSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) }
                if (texto.isBlank() && recientes.isEmpty()) {
                    Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                        Icon(Icons.Filled.History, null, Modifier.size(44.dp), tint = OnSurfaceVariant)
                        Text(L.t("Sin búsquedas recientes", "No recent searches"), style = HeadlineSm, color = OnSurface)
                        Text(L.t("Aquí aparecerán los lugares que busques.", "Places you search for will appear here."),
                            style = BodySm, color = OnSurfaceVariant)
                    }
                } else {
                    val filas = remember(texto, recientes, resultados) {
                        if (texto.isEmpty()) recientes else resultados.map { it.destino() }
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), state = lista, contentPadding = PaddingValues(bottom = 24.dp)) {
                        if (texto.isEmpty()) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(L.t("Recientes", "Recent"), style = BodySmMedium, color = OnSurfaceVariant,
                                        modifier = Modifier.weight(1f))
                                    TextButton(onClick = { confirmarBorrar = true }) {
                                        Text(L.t("Borrar historial", "Clear history"), color = AcentoInterfaz)
                                    }
                                }
                            }
                        } else {
                            item {
                                FilaDestino(Icons.Filled.Search, L.f("Buscar «{0}»", "Search for “{0}”", texto), "",
                                    onClick = ::buscar)
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                        itemsIndexed(filas, key = { _, d -> "${d.nombre}|${d.lat}|${d.lon}" }) { indice, destino ->
                            val anterior = remember(recientes, destino) {
                                recientes.firstOrNull { destino.coincide(it.nombre, it.lat, it.lon) }
                            }
                            val guardado = remember(guardados, destino) { guardados.firstOrNull { destino.coincide(it) } }
                            val arriba = if (indice == 0) 16.dp else 0.dp
                            val abajo = if (indice == filas.lastIndex) 16.dp else 0.dp
                            Column(Modifier.clip(RoundedCornerShape(arriba, arriba, abajo, abajo))) {
                                FilaQuitable(enabled = anterior != null, onQuitar = {
                                    anterior?.let(HistorialDestinosStore::quitar)
                                }, accion = L.t("Quitar del historial", "Remove from history")) {
                                    FilaDestino(if (anterior != null) Icons.Filled.History else Icons.Filled.Place,
                                        destino.nombre, destino.detalle, onClick = { elegir(destino) }) {
                                        val etiqueta = when {
                                            guardado == null -> L.t("Guardar lugar", "Save place")
                                            guardado.esFijo -> L.t("Guardado", "Saved")
                                            else -> L.t("Quitar de Guardados", "Remove from Saved")
                                        }
                                        IconButton(enabled = guardado?.esFijo != true, onClick = {
                                            if (guardado != null) porQuitar = guardado
                                            else vm.guardarDestino(destino) { correcto ->
                                                mensaje = avisoGuardado(correcto)
                                            }
                                        }) {
                                            Icon(if (guardado == null) Icons.Filled.BookmarkBorder else Icons.Filled.Bookmark,
                                                "$etiqueta, ${destino.nombre}", tint = AcentoInterfaz)
                                        }
                                    }
                                }
                                if (indice < filas.lastIndex) HorizontalDivider(Modifier.padding(start = 62.dp),
                                    thickness = 0.5.dp, color = OutlineVariant.copy(alpha = .55f))
                            }
                        }
                    }
                    if (mostrarCredito) {
                        val uri = LocalUriHandler.current
                        TextButton(onClick = { uri.openUri("https://www.openstreetmap.org/copyright") },
                            modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("© OpenStreetMap contributors", style = BodyXs, color = OnSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (confirmarBorrar) AlertDialog(onDismissRequest = { confirmarBorrar = false },
        title = { Text(L.t("¿Borrar el historial de búsqueda?", "Clear search history?")) },
        confirmButton = { TextButton(onClick = { HistorialDestinosStore.borrar(); confirmarBorrar = false }) { Text(L.t("Borrar historial", "Clear history")) } },
        dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text(L.t("Cancelar", "Cancel")) } })
    porQuitar?.let { lugar ->
        AlertDialog(onDismissRequest = { porQuitar = null },
            title = { Text(L.f("¿Quitar «{0}» de Guardados?", "Remove “{0}” from Saved?", lugar.nombre)) },
            confirmButton = { TextButton(onClick = {
                porQuitar = null
                vm.quitarDestino(lugar) { mensaje = avisoGuardado(it) }
            }) { Text(L.t("Quitar", "Remove"), color = AppError) } },
            dismissButton = { TextButton(onClick = { porQuitar = null }) { Text(L.t("Cancelar", "Cancel")) } })
    }
}

private fun avisoGuardado(correcto: Boolean): String? {
    if (!correcto) return L.t("No se pudieron cambiar tus lugares guardados.", "Couldn't update your saved places.")
    AppHaptics.exito()
    return null
}

@Composable
private fun FilaDestino(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit,
                        accion: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(SuperficieAgrupada).padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clickable(onClick = onClick).heightIn(min = 60.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(OnSurfaceVariant.copy(alpha = .10f)),
                contentAlignment = Alignment.Center) {
                Icon(icono, null, tint = if (icono == Icons.Filled.History) OnSurfaceVariant else AcentoInterfaz,
                    modifier = Modifier.size(21.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(titulo, style = BodyMdMedium, color = OnSurface)
                if (detalle.isNotBlank()) Text(detalle, style = BodySm, color = OnSurfaceVariant)
            }
        }
        accion()
    }
}
