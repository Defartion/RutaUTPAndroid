package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.ConectividadService
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.places.BusquedaLocalDestinos
import com.example.rutautpnative.data.places.DestinoReciente
import com.example.rutautpnative.data.places.HistorialDestinosStore
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BuscarDestinoSheet(vm: MapaViewModel, onCerrar: () -> Unit) {
    var consulta by remember { mutableStateOf("") }
    var sugerencias by remember { mutableStateOf<List<PlacesService.Sugerencia>>(emptyList()) }
    var buscando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var confirmarBorrar by remember { mutableStateOf(false) }
    val red by ConectividadService.estado.collectAsState()
    val manual by ConectividadService.manual.collectAsState()
    val offline = manual || red == ConectividadService.Estado.SIN_CONEXION
    val recientes by HistorialDestinosStore.historial.collectAsState()
    val guardados by LugaresStore.observar().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val foco = LocalFocusManager.current

    fun elegir(destino: DestinoReciente) {
        HistorialDestinosStore.guardar(destino)
        vm.seleccionarLugarExterno(destino.nombre, destino.lat, destino.lon)
        foco.clearFocus()
        onCerrar()
    }

    suspend fun buscar() {
        val texto = consulta.trim()
        if (texto.isBlank()) return
        val r = if (offline) BusquedaLocalDestinos.buscar(texto, vm.userRealCoordinate ?: vm.coordenadaInicio).firstOrNull()
        else when (val resultado = PlacesService.buscarTexto(texto)) {
            is PlacesService.Resultado.Exito -> PlacesService.Sugerencia(resultado.nombre, "", resultado.lat, resultado.lon)
            else -> null
        }
        if (consulta.trim() != texto || offline != ConectividadService.soloDatosLocales) return
        if (r != null) elegir(DestinoReciente(r.nombre, r.direccion, r.lat, r.lon))
        else mensaje = L.t("No encontramos ese lugar en el área de servicio.", "That place was not found in the service area.")
    }

    LaunchedEffect(consulta, offline) {
        sugerencias = emptyList(); mensaje = null; buscando = false
        val texto = consulta.trim()
        if (texto.length < 2) return@LaunchedEffect
        buscando = true
        if (!offline) delay(400)
        sugerencias = if (offline) BusquedaLocalDestinos.buscar(texto, vm.userRealCoordinate ?: vm.coordenadaInicio)
        else when (val resultado = PlacesService.buscarSugerencias(texto)) {
            is PlacesService.ResultadoSugerencias.Exito -> resultado.sugerencias
            else -> emptyList()
        }
        buscando = false
    }

    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Buscar destino", "Search destination"), style = HeadlineMd, modifier = Modifier.weight(1f))
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
            }
            OutlinedTextField(value = consulta, onValueChange = { consulta = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (offline) L.t("Paradero o lugar guardado", "Stop or saved place") else L.t("¿A dónde vas hoy?", "Where are you going today?")) },
                leadingIcon = { Icon(if (offline) Icons.Filled.CloudOff else Icons.Filled.Search, null) },
                trailingIcon = { if (consulta.isNotBlank()) IconButton(onClick = { consulta = "" }) { Icon(Icons.Filled.Cancel, L.t("Limpiar búsqueda", "Clear search")) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { foco.clearFocus(); scope.launch { buscar() } }), singleLine = true)
            mensaje?.let { Text(it, style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp)) }
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), contentPadding = PaddingValues(vertical = 12.dp)) {
                if (consulta.isBlank()) {
                    if (recientes.isNotEmpty()) {
                        item { Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(L.t("Recientes", "Recent"), style = HeadlineSm, modifier = Modifier.weight(1f))
                            TextButton(onClick = { confirmarBorrar = true }) { Text(L.t("Borrar historial", "Clear history")) }
                        } }
                        items(recientes) { destino -> FilaDestino(Icons.Filled.History, destino.nombre, destino.detalle) { elegir(destino) } }
                    }
                    item { Text(L.t("Guardados", "Saved"), style = HeadlineSm, modifier = Modifier.padding(vertical = 8.dp)) }
                    items(guardados.filter { it.lat != null && it.lon != null }) { lugar ->
                        FilaDestino(Icons.Filled.Bookmark, lugar.nombre, lugar.direccion) { elegir(DestinoReciente(lugar.nombre, lugar.direccion, lugar.lat!!, lugar.lon!!)) }
                    }
                    item { Text(L.t("Sugeridos", "Suggested"), style = HeadlineSm, modifier = Modifier.padding(vertical = 8.dp)) }
                    items(vm.destinos.filter { it.id in setOf(2, 4, 5, 900) }) { destino ->
                        FilaDestino(destino.icon, destino.label, "") { elegir(DestinoReciente(destino.label, "", destino.lat, destino.lon)) }
                    }
                } else {
                    item { FilaDestino(Icons.Filled.Search, L.f("Buscar «{0}»", "Search for “{0}”", consulta), "") { foco.clearFocus(); scope.launch { buscar() } } }
                    if (buscando) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    items(sugerencias) { item -> FilaDestino(Icons.Filled.Place, item.nombre, item.direccion) { elegir(DestinoReciente(item.nombre, item.direccion, item.lat, item.lon)) } }
                }
            }
        }
    }
    if (confirmarBorrar) AlertDialog(onDismissRequest = { confirmarBorrar = false },
        title = { Text(L.t("¿Borrar el historial de búsqueda?", "Clear search history?")) },
        confirmButton = { TextButton(onClick = { HistorialDestinosStore.borrar(); confirmarBorrar = false }) { Text(L.t("Borrar historial", "Clear history")) } },
        dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

@Composable
private fun FilaDestino(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AppPrimary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = BodyMdMedium, color = OnSurface)
            if (detalle.isNotBlank()) Text(detalle, style = BodySm, color = OnSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant)
    }
}
