package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rutautpnative.data.*
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

@Composable
fun GuardadoScreen(router: AppRouter, viewModel: GuardadoViewModel = viewModel(), estado: EstadoGuardadoViewModel = viewModel()) {
    val lugares by viewModel.lugares.collectAsState()
    val lineas by viewModel.lineas.collectAsState()
    val catalogo by viewModel.catalogo.collectAsState()
    val cargandoCatalogo by viewModel.cargandoCatalogo.collectAsState()
    val errorCatalogo by viewModel.errorCatalogo.collectAsState()
    val lugaresInvalidos by LugaresStore.datosInvalidos.collectAsState()
    val lineasInvalidas by LineasGuardadasStore.datosInvalidos.collectAsState()
    var tab by estado::pestana
    var anadirLugar by remember { mutableStateOf(false) }
    var anadirLinea by remember { mutableStateOf(false) }
    var seleccionado by remember { mutableStateOf<LugarGuardado?>(null) }
    var editar by remember { mutableStateOf<LugarGuardado?>(null) }
    var linea by remember { mutableStateOf<RutaGTFS?>(null) }
    var explorar by remember { mutableStateOf<RutaGTFS?>(null) }
    var paraderosMapa by remember { mutableStateOf(false) }
    val paraderos = remember(catalogo) { catalogo.flatMap { it.paraderos }.distinctBy { it.id } }
    val guardadosParadero = remember(lugares, paraderos) { lugares.filter { it.esParaderoGuardadoEn(paraderos) } }
    val guardadosLugar = remember(lugares, guardadosParadero) { lugares.filter { lugar -> guardadosParadero.none { it.id == lugar.id } } }
    LaunchedEffect(router.lugarGuardadoPendiente, lugares) {
        lugares.firstOrNull { it.id == router.lugarGuardadoPendiente }?.let { seleccionado = it; tab = 0; router.lugarGuardadoPendiente = null }
    }
    var confirmarReinicioLineas by remember { mutableStateOf(false) }
    var errorReinicioLineas by remember { mutableStateOf(false) }
    var lineasReiniciadas by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val catalogoDisponible = !cargandoCatalogo && errorCatalogo == null
    // Resumen junto a «Añadir», con singular y plural como en iOS.
    val resumen = if (tab == 0) {
        if (lugaresInvalidos) L.t("Lugares", "Places")
        else if (lugares.size == 1) L.t("1 guardado", "1 saved") else L.f("{0} guardados", "{0} saved", lugares.size.toString())
    } else {
        if (!catalogoDisponible || lineasInvalidas) L.t("Líneas", "Lines")
        else if (lineas.size == 1) L.t("1 línea", "1 line") else L.f("{0} líneas", "{0} lines", lineas.size.toString())
    }
    Scaffold(containerColor = AppBackground, contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = { BottomNavBar(router) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            CabeceraSeccion(L.t("Guardado", "Saved"), Icons.Filled.Bookmark)
            SelectorSeccion(listOf(OpcionSeccion(L.t("Lugares", "Places"), Icons.Filled.Place),
                OpcionSeccion(L.t("Líneas", "Lines"), Icons.Filled.DirectionsBus)), tab) { indice ->
                SeniasPresenterAccion(if (indice == 0) "guardado.lugares" else "guardado.lineas") { tab = indice }
            }
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(resumen, style = BodySm, color = OnSurfaceVariant)
                Button(onClick = {
                    AppHaptics.impacto(medio = true)
                    SeniasPresenterAccion(if (tab == 0) "guardado.anadir_lugar" else "guardado.anadir_linea") { if (tab == 0) anadirLugar = true else anadirLinea = true }
                }, enabled = if (tab == 0) !lugaresInvalidos else !lineasInvalidas,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill),
                    modifier = Modifier.semantics { contentDescription = if (tab == 0) L.t("Añadir lugar guardado", "Add saved place") else L.t("Añadir línea guardada", "Add saved line") }) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(if (tab == 0) L.t("Añadir lugar", "Add place") else L.t("Añadir línea", "Add line"), style = BodySmMedium)
                }
            }
            LazyColumn(Modifier.weight(1f), state = estado.lista, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (tab == 0) {
                    if (lugaresInvalidos) item {
                        AvisoRecuperacion(L.t("No se pudieron leer tus lugares. Los datos originales se conservaron; no se guardarán cambios hasta poder leerlos.",
                            "Your places could not be read. The original data was preserved; changes will not be saved until it can be read.")) {
                            OutlinedButton(onClick = { viewModel.reintentarLecturaLugares() }) { Text(L.t("Reintentar lectura", "Retry reading"), color = AcentoInterfaz) }
                        }
                    } else {
                        item(key = "lugares") {
                            GrupoGuardado(L.t("Lugares guardados", "Saved places"), guardadosLugar.size) {
                                if (guardadosLugar.isEmpty()) VacioGuardado(Icons.Filled.BookmarkRemove, L.t("Aún no tienes lugares guardados", "No saved places yet"),
                                    L.t("Toca Añadir lugar para guardar tu primer lugar.", "Tap Add place to save your first place."))
                                guardadosLugar.forEachIndexed { i, lugar ->
                                    if (i > 0) DivisorSeccion(72)
                                    FilaQuitable(enabled = !lugar.esFijo, onQuitar = { viewModel.eliminar(lugar) }) {
                                        LugarRow(lugar, esParadero = false) { AppHaptics.seleccion(); seleccionado = lugar }
                                    }
                                }
                            }
                        }
                        item(key = "paraderos") {
                            GrupoGuardado(L.t("Paraderos guardados", "Saved stops"), if (catalogoDisponible || guardadosParadero.isNotEmpty()) guardadosParadero.size else null) {
                                guardadosParadero.forEachIndexed { i, lugar ->
                                    if (i > 0) DivisorSeccion(72)
                                    LugarRow(lugar, esParadero = true) { AppHaptics.seleccion(); seleccionado = lugar }
                                }
                                if (guardadosParadero.isNotEmpty()) DivisorSeccion(16)
                                when {
                                    cargandoCatalogo -> Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AcentoInterfaz)
                                        Text(L.t("Cargando paraderos…", "Loading stops…"), style = BodySm, color = OnSurfaceVariant)
                                    }
                                    errorCatalogo != null -> AvisoRecuperacion(errorCatalogo ?: "", Modifier.padding(16.dp)) {
                                        OutlinedButton(onClick = { viewModel.cargarCatalogo(true) }) { Text(L.t("Reintentar", "Try again"), color = AcentoInterfaz) }
                                    }
                                    guardadosParadero.isEmpty() -> Text(L.t("Guarda un paradero en el mapa y lo encontrarás aquí.", "Save a stop on the map to find it here."),
                                        style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                                }
                                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button) { AppHaptics.impacto(); paraderosMapa = true }
                                    .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.Map, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                                    Text(L.t("Explorar paraderos", "Explore stops"), style = BodyMdMedium, color = AcentoInterfaz)
                                }
                            }
                        }
                    }
                } else {
                    if (lineasReiniciadas) item {
                        AvisoRecuperacion(L.t("El original se guardó antes de reiniciar las líneas.", "The original data was backed up before resetting saved lines.")) {}
                    }
                    if (lineasInvalidas) item {
                        AvisoRecuperacion(L.t("No se pudieron leer tus líneas guardadas. Los datos originales se conservan y los cambios están bloqueados.",
                            "Your saved lines could not be read. The original data has been preserved and changes are blocked.")) {
                            OutlinedButton(onClick = { viewModel.reintentarLecturaLineas() }) { Text(L.t("Reintentar lectura", "Retry reading"), color = AcentoInterfaz) }
                            TextButton(onClick = { confirmarReinicioLineas = true }) { Text(L.t("Respaldar y reiniciar líneas", "Back up and reset saved lines"), color = AppError) }
                        }
                    }
                    when {
                        cargandoCatalogo -> item {
                            Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AcentoInterfaz)
                                Text(L.t("Cargando líneas…", "Loading routes…"), style = BodySm, color = OnSurfaceVariant)
                            }
                        }
                        errorCatalogo != null -> item {
                            AvisoRecuperacion(errorCatalogo ?: "") {
                                OutlinedButton(onClick = { viewModel.cargarCatalogo(true) }, enabled = !cargandoCatalogo) { Text(L.t("Reintentar", "Try again"), color = AcentoInterfaz) }
                            }
                        }
                        lineas.isEmpty() -> if (!lineasInvalidas) item {
                            VacioGuardado(Icons.Filled.DirectionsBus, L.t("No tienes líneas guardadas", "No saved lines"),
                                L.t("Toca Añadir línea para consultar el catálogo oficial.", "Tap Add line to browse the official catalog."), tarjeta = true)
                        }
                        else -> item(key = "lineas") {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SuperficieAgrupada)) {
                                lineas.forEachIndexed { i, ruta ->
                                    if (i > 0) DivisorSeccion(32)
                                    FilaQuitable(enabled = !lineasInvalidas, onQuitar = { viewModel.quitarLinea(ruta.id) }) {
                                        LineaGuardadaRow(ruta) { AppHaptics.seleccion(); linea = ruta }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmarReinicioLineas) AlertDialog(onDismissRequest = { confirmarReinicioLineas = false },
        title = { Text(L.t("¿Empezar una nueva lista de líneas?", "Start a new saved lines list?")) },
        text = { Text(L.t("Se guardará una copia de los datos originales en tus documentos y la lista de líneas quedará vacía. Tus lugares no cambian.",
            "A copy of the original data will be saved in your documents and the saved lines list will be empty. Your saved places stay the same.")) },
        confirmButton = { TextButton(onClick = {
            confirmarReinicioLineas = false
            scope.launch {
                runCatching { LineasGuardadasStore.reiniciarConRespaldo() }
                    .onSuccess { lineasReiniciadas = true; viewModel.reintentarLecturaLineas() }
                    .onFailure { errorReinicioLineas = true }
            }
        }) { Text(L.t("Respaldar y reiniciar", "Back up and reset"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmarReinicioLineas = false }) { Text(L.t("Cancelar", "Cancel")) } })
    if (errorReinicioLineas) AlertDialog(onDismissRequest = { errorReinicioLineas = false },
        title = { Text(L.t("No se pudo crear el respaldo", "Unable to create backup")) },
        text = { Text(L.t("Los datos originales se conservan. Comprueba el espacio disponible e inténtalo de nuevo.", "The original data has been preserved. Check available storage and try again.")) },
        confirmButton = { TextButton(onClick = { errorReinicioLineas = false }) { Text(L.t("Aceptar", "OK")) } })
    seleccionado?.let { lugar -> LugarDetailSheet(lugar, router, { editar = lugar; seleccionado = null }, { viewModel.eliminar(lugar); seleccionado = null }, { seleccionado = null }) }
    editar?.let { lugar -> AddLugarSheet({ viewModel.actualizar(it); editar = null }, { editar = null }, lugar) }
    if (anadirLugar) AddLugarSheet({ viewModel.agregar(it); anadirLugar = false }, { anadirLugar = false })
    if (anadirLinea) AddLineaSheet(catalogo, lineas.map { it.id }.toSet(), { viewModel.agregarLinea(it); anadirLinea = false }, { anadirLinea = false }, cargandoCatalogo, errorCatalogo, { viewModel.cargarCatalogo(true) })
    linea?.let { ruta -> LineaDetailSheet(ruta, onVerRecorrido = { linea = null; explorar = ruta }, onQuitar = { viewModel.quitarLinea(ruta.id); linea = null }, onDismiss = { linea = null }) }
    explorar?.let { ruta -> ExploradorRutaScreen(ruta) { explorar = null } }
    if (paraderosMapa) ParaderosIluminadosScreen(catalogo, router) { paraderosMapa = false }
}

private fun SeniasPresenterAccion(clave: String, accion: () -> Unit) = com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia(clave, accion)

/** Grupo tipo Ajustes: título y número encima, filas sobre la tarjeta. */
@Composable
private fun GrupoGuardado(titulo: String, cantidad: Int?, filas: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, style = HeadlineXs, color = OnSurface, modifier = Modifier.weight(1f).semantics { heading() })
            cantidad?.let { Text("$it", style = BodySm.copy(fontFeatureSettings = "tnum"), color = OnSurfaceVariant) }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SuperficieAgrupada), content = filas)
    }
}

/** Aviso de datos que no se pueden leer, con sus acciones. */
@Composable
private fun AvisoRecuperacion(mensaje: String, modifier: Modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SuperficieAgrupada).padding(18.dp),
    acciones: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(mensaje, style = BodySm, color = OnSurfaceVariant)
        acciones()
    }
}

/** Deslizar a la izquierda muestra «Eliminar», como en iOS; TalkBack lo ofrece como acción. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilaQuitable(enabled: Boolean, onQuitar: () -> Unit, contenido: @Composable () -> Unit) {
    if (!enabled) { contenido(); return }
    val estado = rememberSwipeToDismissBoxState(confirmValueChange = { valor ->
        if (valor == SwipeToDismissBoxValue.EndToStart) { AppHaptics.impacto(); onQuitar() }
        false
    })
    SwipeToDismissBox(estado, enableDismissFromStartToEnd = false,
        modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(L.t("Eliminar", "Delete")) { onQuitar(); true }) },
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(AppError).padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                Text(L.t("Eliminar", "Delete"), style = BodyMdMedium, color = Color.White)
            }
        }) {
        Box(Modifier.background(SuperficieAgrupada)) { contenido() }
    }
}

/** Fila de una línea guardada: barra de color, línea, empresa, recorrido y frecuencia. */
@Composable
private fun LineaGuardadaRow(ruta: RutaGTFS, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
        .clearAndSetSemantics {
            contentDescription = L.t("Línea ", "Line ") + ruta.lineaConLetra + ", " + ruta.empresa + ". " + ruta.recorrido + ". " +
                L.t("frecuencia", "frequency") + ": " + ruta.frecuenciaTexto
            role = Role.Button
        }.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(4.dp).height(44.dp).clip(RoundedCornerShape(2.dp)).background(ruta.color))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(L.t("Línea ", "Line ") + ruta.lineaConLetra, style = BodyMd.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = OnSurface)
            Text(ruta.empresa, style = BodySm, color = OnSurfaceVariant, maxLines = 2)
            Text(ruta.recorrido, style = BodySm, color = OnSurfaceVariant, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.Schedule, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                Text(ruta.frecuenciaTexto, style = BodyXs, color = OnSurfaceVariant)
            }
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun TituloGuardado(texto: String, cantidad: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(texto, style = HeadlineXs, color = OnSurface, modifier = Modifier.weight(1f))
        Text(cantidad.toString(), style = BodySm, color = OnSurfaceVariant)
    }
}

@Composable
internal fun VacioGuardado(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, texto: String, tarjeta: Boolean = false) {
    Column(Modifier.fillMaxWidth().then(if (tarjeta) Modifier.clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada) else Modifier)
        .semantics(mergeDescendants = true) {}.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(32.dp))
        Text(titulo, style = HeadlineXs, color = OnSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(texto, style = BodySm, color = OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
