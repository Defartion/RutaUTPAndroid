package com.example.rutautpnative.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.*
import com.example.rutautpnative.data.monedero.MonederoStore
import com.example.rutautpnative.data.notificaciones.NotificacionesService
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

//----Respaldos y recuperación (RespaldosRecuperacionSheet.swift de iOS 2623a83)----
// Crear, importar, restaurar, exportar y eliminar respaldos de los datos del
// usuario. Las copias sobreviven a la pantalla que las creó; se releen desde
// disco. La lógica de archivos vive en RespaldoDatos. iOS comparte la copia
// con la hoja del sistema; Android la exporta al almacenamiento que elija el
// usuario. Debajo siguen los restablecimientos de sección.

private data class FilaRespaldo(val archivo: File, val contenido: RespaldoDatos.Contenido?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RespaldosRecuperacionSheet(onCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var filas by remember { mutableStateOf<List<FilaRespaldo>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var abierta by remember { mutableStateOf<FilaRespaldo?>(null) }
    var exportar by remember { mutableStateOf<File?>(null) }
    var confirmarReinicio by remember { mutableStateOf<String?>(null) }
    var porEliminar by remember { mutableStateOf<FilaRespaldo?>(null) }
    // Avisos como las alertas de iOS: título y explicación.
    var aviso by remember { mutableStateOf<Pair<String, String>?>(null) }
    var ocupado by remember { mutableStateOf(false) }

    suspend fun recargar() {
        cargando = true
        filas = withContext(Dispatchers.IO) {
            RecuperacionPreferencias.listar(ctx).map { FilaRespaldo(it, runCatching { RespaldoDatos.leer(it) }.getOrNull()) }
        }
        abierta = abierta?.let { a -> filas.firstOrNull { it.archivo == a.archivo } }
        cargando = false
    }
    fun operar(tituloError: String = L.t("No se pudo completar", "Couldn't complete"), bloque: suspend () -> Pair<String, String>) {
        if (ocupado) return
        ocupado = true
        scope.launch {
            aviso = try { bloque() } catch (e: Exception) { tituloError to RespaldoDatos.mensaje(e) }
            recargar()
            ocupado = false
        }
    }
    val destino = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val archivo = exportar
        if (uri != null && archivo != null) scope.launch {
            aviso = withContext(Dispatchers.IO) { runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { output -> archivo.inputStream().use { it.copyTo(output) } } ?: error("Destino no disponible")
                L.t("Copia exportada.", "Backup exported.") to ""
            }.getOrElse { L.t("No se pudo completar", "Couldn't complete") to L.t("No se pudo exportar la copia.", "Could not export backup.") } }
        }
    }
    val origen = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) operar(L.t("No se pudo importar", "Couldn't import")) {
            withContext(Dispatchers.IO) { RespaldoDatos.importar(ctx, uri) }
            L.t("Respaldo importado", "Backup imported") to L.t("Ábrelo en la lista para elegir qué restaurar.", "Open it in the list to choose what to restore.")
        }
    }
    LaunchedEffect(Unit) { recargar() }

    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        BackHandler(enabled = abierta != null) { abierta = null }
        val detalle = abierta
        if (detalle?.contenido != null) {
            DetalleRespaldo(
                fila = detalle, ocupado = ocupado,
                onVolver = { abierta = null },
                onRestaurar = { categorias ->
                    operar {
                        RespaldoDatos.restaurar(ctx, detalle.contenido, categorias)
                        abierta = null
                        L.t("Respaldo restaurado", "Backup restored") to L.f("Se restauró: {0}. La copia de tus datos anteriores está en la lista.",
                            "Restored: {0}. The copy of your previous data is in the list.", categorias.sortedBy { it.ordinal }.joinToString(", ") { it.titulo })
                    }
                },
                onExportar = { exportar = detalle.archivo; destino.launch("RutaUTP-" + detalle.archivo.name) },
                onEliminar = { porEliminar = detalle }
            )
        } else Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.94f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Respaldos guardados", "Saved backups"), style = HeadlineSm, color = OnSurface,
                    modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
                TextButton(onClick = onCerrar) { Text(L.t("Listo", "Done"), color = AcentoInterfaz) }
            }
            Grupo {
                FilaAccion(Icons.Filled.AddCircle, L.t("Crear respaldo ahora", "Back up now"), !ocupado) {
                    operar(L.t("No se pudo crear el respaldo", "Couldn't create backup")) {
                        withContext(Dispatchers.IO) { RespaldoDatos.crearManual(ctx) }
                        L.t("Respaldo creado", "Backup created") to L.t("Ya está en la lista. Puedes compartirlo para guardarlo en Archivos o en otro dispositivo.",
                            "It's in the list. You can share it to save it in Files or on another device.")
                    }
                }
                HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 52.dp))
                FilaAccion(Icons.Filled.Download, L.t("Importar desde Archivos", "Import from Files"), !ocupado) {
                    runCatching { origen.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                }
            }
            Text(
                L.t("Guarda tus lugares, líneas, accesos de Seguridad, cupones, lugares de subida, contacto de emergencia, datos personales y preferencias. No incluye fotos, tarjetas, monedero, notificaciones ni la conexión de transporte.",
                    "Saves your places, lines, safety shortcuts, coupons, boarding spots, emergency contact, personal details and preferences. Photos, cards, wallet, notifications and the transport connection aren't included."),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
            )
            if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())

            EncabezadoRespaldos(L.t("Respaldos guardados", "Saved backups"))
            when {
                cargando && filas.isEmpty() -> Text(L.t("Leyendo respaldos…", "Reading backups…"), style = BodySm, color = OnSurfaceVariant)
                filas.isEmpty() -> Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Inventory2, null, tint = OnSurfaceVariant, modifier = Modifier.size(36.dp))
                    Text(L.t("Sin respaldos guardados", "No saved backups"), style = BodyMdMedium, color = OnSurface)
                    Text(L.t("Crea un respaldo para recuperar tus datos si cambias de opinión o reinicias una sección. También aparecerán aquí las copias que la app guarda antes de reiniciar datos.",
                        "Create a backup to recover your data if you change your mind or reset a section. Copies the app saves before resetting data will also appear here."),
                        style = BodySm, color = OnSurfaceVariant)
                }
                else -> Grupo {
                    filas.forEachIndexed { i, fila ->
                        if (i > 0) HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 16.dp))
                        FilaRespaldoVista(fila, onAbrir = { if (fila.contenido != null) abierta = fila },
                            onExportar = { exportar = fila.archivo; destino.launch("RutaUTP-" + fila.archivo.name) },
                            onEliminar = { porEliminar = fila })
                    }
                }
            }

            EncabezadoRespaldos(L.t("Restablecer secciones", "Reset sections"))
            Grupo {
                listOf("lugares" to L.t("Lugares guardados", "Saved places"), "lineas" to L.t("Líneas guardadas", "Saved routes"),
                    "monedero" to L.t("Monedero demo", "Demo wallet"), "notificaciones" to L.t("Notificaciones", "Notifications")).forEachIndexed { i, (id, titulo) ->
                    if (i > 0) HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 16.dp))
                    TextButton(onClick = { confirmarReinicio = id }, enabled = !ocupado, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(L.t("Restablecer", "Reset") + " · " + titulo, color = AppError, modifier = Modifier.weight(1f))
                    }
                }
            }
            Text(L.t("Restablecer un grupo guarda primero sus datos originales y después lo devuelve a sus valores iniciales.",
                "Resetting a group first saves its original data and then returns it to initial values."),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }

    porEliminar?.let { fila ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text(L.t("¿Eliminar este respaldo?", "Delete this backup?")) },
            text = { Text(L.t("Se borrará del teléfono y no se puede deshacer. Las copias que hayas exportado se conservan.",
                "It will be deleted from the phone and can't be undone. Copies you've exported are kept.")) },
            confirmButton = { TextButton(onClick = {
                porEliminar = null
                operar(L.t("No se pudo eliminar", "Couldn't delete")) {
                    withContext(Dispatchers.IO) { RespaldoDatos.eliminar(ctx, fila.archivo) }
                    if (abierta?.archivo == fila.archivo) abierta = null
                    L.t("Respaldo eliminado.", "Backup deleted.") to ""
                }
            }) { Text(L.t("Eliminar", "Delete"), color = AppError) } },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text(L.t("Cancelar", "Cancel")) } }
        )
    }
    aviso?.let { (titulo, texto) -> AlertDialog(onDismissRequest = { aviso = null },
        title = { Text(titulo) }, text = if (texto.isEmpty()) null else ({ Text(texto) }),
        confirmButton = { TextButton(onClick = { aviso = null }) { Text(L.t("Aceptar", "OK")) } }) }
    confirmarReinicio?.let { grupo -> AlertDialog(onDismissRequest = { confirmarReinicio = null },
        title = { Text(L.t("¿Restablecer este grupo?", "Reset this group?")) },
        text = { Text(L.t("Se guardará una copia de los datos actuales antes de sustituirlos. Las demás preferencias se conservan.", "A copy of current data will be saved before replacement. Other preferences are preserved.")) },
        confirmButton = { TextButton(onClick = {
            confirmarReinicio = null
            operar {
                withContext(Dispatchers.IO) {
                    when (grupo) {
                        "lugares" -> LugaresStore.reiniciarConRespaldo()
                        "lineas" -> LineasGuardadasStore.reiniciarConRespaldo()
                        "monedero" -> MonederoStore.reiniciarConRespaldo()
                        else -> NotificacionesService.reiniciarConRespaldo()
                    }
                }
                L.t("Datos restablecidos y copia conservada.", "Data reset and backup preserved.") to ""
            }
        }) { Text(L.t("Guardar copia y restablecer", "Back up and reset")) } },
        dismissButton = { TextButton(onClick = { confirmarReinicio = null }) { Text(L.t("Cancelar", "Cancel")) } }) }
}

@Composable
private fun Grupo(contenido: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada, modifier = Modifier.fillMaxWidth()) { Column(content = contenido) }
}

@Composable
private fun EncabezadoRespaldos(texto: String) {
    Text(texto.uppercase(), style = LabelCapsSm, color = OnSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp).semantics { heading() })
}

@Composable
private fun FilaAccion(icono: androidx.compose.ui.graphics.vector.ImageVector, texto: String, habilitado: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = habilitado, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
        Text(texto, style = BodyMd, color = if (habilitado) AcentoInterfaz else OnSurfaceVariant)
    }
}

private fun fechaRespaldo(ms: Long?): String = ms?.let {
    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, java.util.Locale.forLanguageTag(L.codigo))
        .format(java.util.Date(it))
}.orEmpty()

@Composable
private fun FilaRespaldoVista(fila: FilaRespaldo, onAbrir: () -> Unit, onExportar: () -> Unit, onEliminar: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val contenido = fila.contenido
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = contenido != null, onClick = onAbrir).padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(contenido?.titulo ?: L.t("Archivo de respaldo", "Backup file"), style = BodyMdMedium, color = OnSurface)
            if (contenido == null) Text(L.t("No se pudo leer su contenido", "Couldn't read its contents"), style = BodyXs, color = AppError)
            Text(fechaRespaldo(contenido?.fechaMs ?: fila.archivo.lastModified()), style = BodyXs, color = OnSurfaceVariant)
            contenido?.categorias?.takeIf { it.isNotEmpty() }?.let { cats ->
                Text(cats.joinToString(", ") { it.titulo }, style = BodyXs, color = OnSurfaceVariant, maxLines = 2)
            }
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, L.t("Más opciones", "More options"), tint = OnSurfaceVariant) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(L.t("Exportar", "Export")) }, leadingIcon = { Icon(Icons.Filled.Upload, null) },
                    onClick = { menu = false; onExportar() })
                DropdownMenuItem(text = { Text(L.t("Eliminar", "Delete"), color = AppError) }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = AppError) },
                    onClick = { menu = false; onEliminar() })
            }
        }
    }
}

/// Qué guarda la copia y qué categorías restaurar. Restaurar guarda primero
/// una copia automática de los valores actuales.
@Composable
private fun DetalleRespaldo(
    fila: FilaRespaldo, ocupado: Boolean, onVolver: () -> Unit,
    onRestaurar: (Set<RespaldoDatos.Categoria>) -> Unit, onExportar: () -> Unit, onEliminar: () -> Unit
) {
    val contenido = fila.contenido ?: return
    var elegidas by remember(fila.archivo) { mutableStateOf(contenido.categorias.toSet()) }
    var confirmar by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().fillMaxHeight(0.94f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L.t("Volver", "Back"), tint = OnSurface) }
            Column(Modifier.weight(1f)) {
                Text(contenido.titulo, style = HeadlineBody, color = OnSurface, modifier = Modifier.semantics { heading() })
                Text(fechaRespaldo(contenido.fechaMs ?: fila.archivo.lastModified()), style = BodyXs, color = OnSurfaceVariant)
            }
        }
        Grupo {
            FilaConstancia(L.t("Fecha", "Date"), fechaRespaldo(contenido.fechaMs ?: fila.archivo.lastModified()).ifEmpty { L.t("Sin fecha disponible", "No date available") })
            HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 16.dp))
            FilaConstancia(L.t("Tamaño", "Size"), android.text.format.Formatter.formatShortFileSize(androidx.compose.ui.platform.LocalContext.current, fila.archivo.length()))
            HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 16.dp))
            FilaConstancia(L.t("Archivo", "File"), fila.archivo.name)
        }
        EncabezadoRespaldos(L.t("Qué restaurar", "What to restore"))
        Grupo {
            contenido.categorias.forEachIndexed { i, categoria ->
                if (i > 0) HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 56.dp))
                val marcada = categoria in elegidas
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .toggleable(marcada, role = Role.Checkbox) { elegidas = if (it) elegidas + categoria else elegidas - categoria }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Checkbox(checked = marcada, onCheckedChange = null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(categoria.titulo, style = BodyMd, color = OnSurface)
                        Text(contenido.resumen(categoria), style = BodyXs, color = OnSurfaceVariant)
                    }
                }
            }
        }
        if (contenido.ignoradas > 0) {
            Text(L.f("Se ignoran {0} valores que esta versión de la app no reconoce.",
                "{0} values that this version of the app doesn't recognize are ignored.", contenido.ignoradas.toString()),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        }
        Button(
            onClick = { confirmar = true }, enabled = elegidas.isNotEmpty() && !ocupado,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)
        ) { Text(L.t("Restaurar selección", "Restore selection")) }
        Text(L.t("Antes de restaurar se guarda una copia automática de tus datos actuales: si cambias de opinión, restáurala desde esta lista.",
            "Before restoring, an automatic copy of your current data is saved: if you change your mind, restore it from this list."),
            style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        Grupo {
            FilaAccion(Icons.Filled.Upload, L.t("Exportar", "Export"), !ocupado, onExportar)
            HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 52.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = !ocupado, onClick = onEliminar).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Filled.Delete, null, tint = AppError, modifier = Modifier.size(22.dp))
                Text(L.t("Eliminar respaldo", "Delete backup"), style = BodyMd, color = AppError)
            }
        }
    }
    if (confirmar) AlertDialog(
        onDismissRequest = { confirmar = false },
        title = { Text(L.t("¿Restaurar este respaldo?", "Restore this backup?")) },
        text = { Text(L.f("Se sustituirán tus datos actuales de: {0}.", "Your current data will be replaced for: {0}.",
            elegidas.sortedBy { it.ordinal }.joinToString(", ") { it.titulo })) },
        confirmButton = { TextButton(onClick = { confirmar = false; onRestaurar(elegidas) }) { Text(L.t("Restaurar", "Restore")) } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text(L.t("Cancelar", "Cancel")) } }
    )
}
