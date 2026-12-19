package com.example.rutautpnative.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.ContactoEmergencia
import com.example.rutautpnative.data.PreferenciasPerfilStore
import com.example.rutautpnative.data.geo.Geocodificacion
import com.example.rutautpnative.data.ubicacion.LocationService
import com.example.rutautpnative.data.ubicacion.UbicacionUnaVez
import com.example.rutautpnative.model.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.MapaUbicacionPicker
import com.example.rutautpnative.ui.screens.marcarTelefono
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Date

//----Reportar incidente (ReportarSheet de iOS a6e75ab)----
// Compartido por el Mapa (REPORTAR) y Seguridad (Reportar).
// - La hoja empieza por lo que pasó: un reporte de seguridad estructurado (qué
//   pasó, qué se llevaron, dónde y cuándo), llamada al 105 y descripción
//   opcional, dictada o escrita.
// - Sin «Tipo de reporte»: los otros reportes son filas que abren su propio
//   formulario: «Cambios de ruta, obras o tráfico» (su hoja de siempre) y
//   «Sugerencia o comentario», que reúne lo que antes eran Sugerencia y Otro.
// - Al enviar, la misma hoja confirma y, en una alerta, sugiere qué hacer.
//   Mensaje honesto: en esta versión el reporte no se envía a ningún servidor.

private const val MAX_CARACTERES = 200

private enum class PaginaReporte { FORMULARIO, SUGERENCIA }

private data class RegistroReporte(val tipo: TipoReporte, val fecha: Date)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportarIncidenteSheet(
    onDismiss: () -> Unit,
    onAbrirCambios: () -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var pagina by remember { mutableStateOf(PaginaReporte.FORMULARIO) }
    var reporte by remember { mutableStateOf(ReporteSeguridad()) }
    var descripcion by remember { mutableStateOf("") }
    var textoSugerencia by remember { mutableStateOf("") }
    var registro by remember { mutableStateOf<RegistroReporte?>(null) }
    var llamada by remember { mutableStateOf<LineaAyuda?>(null) }
    var direccion by remember { mutableStateOf<String?>(null) }
    var buscandoDireccion by remember { mutableStateOf(false) }
    var tareaDireccion by remember { mutableStateOf<Job?>(null) }
    val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun fijarUbicacion(punto: LatLng?) {
        tareaDireccion?.cancel()
        reporte = reporte.copy(coordenada = punto)
        direccion = null
        buscandoDireccion = punto != null
        if (punto != null) tareaDireccion = scope.launch {
            direccion = Geocodificacion.direccionDe(punto, contexto)
            buscandoDireccion = false
        }
    }

    // Nombre del contacto de emergencia; null si no hay un número válido.
    val nombreContacto = PreferenciasPerfilStore.emergenciaNombre.takeIf { ContactoEmergencia.telefonoValido(PreferenciasPerfilStore.emergenciaNumero) != null }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = estadoHoja, containerColor = AppBackground) {
        BackHandler(pagina == PaginaReporte.SUGERENCIA && registro == null) { pagina = PaginaReporte.FORMULARIO }
        val actual = registro
        when {
            actual != null -> {
                val esAlerta = actual.tipo == TipoReporte.ALERTA
                ReporteRegistrado(
                    resumen = if (esAlerta) resumenAlerta(reporte, direccion, buscandoDireccion) else emptyList(),
                    pasos = if (esAlerta) reporte.pasos(nombreContacto) else emptyList(),
                    textoCompartir = if (esAlerta) reporte.textoCompartir(descripcion, direccion, actual.fecha) else null,
                    alLlamar = { llamada = it },
                    alTerminar = onDismiss
                )
            }
            pagina == PaginaReporte.SUGERENCIA -> FormularioSugerencia(
                texto = textoSugerencia,
                onTexto = { textoSugerencia = it },
                onVolver = { pagina = PaginaReporte.FORMULARIO },
                onEnviar = { AppHaptics.exito(); registro = RegistroReporte(TipoReporte.SUGERENCIA, Date()); pagina = PaginaReporte.FORMULARIO }
            )
            else -> FormularioAlerta(
                reporte = reporte,
                onReporte = { reporte = it },
                descripcion = descripcion,
                onDescripcion = { descripcion = it },
                direccion = direccion,
                buscandoDireccion = buscandoDireccion,
                onUbicacion = ::fijarUbicacion,
                onLlamar = { llamada = it },
                onCancelar = onDismiss,
                onAbrirCambios = onAbrirCambios,
                onSugerencia = { pagina = PaginaReporte.SUGERENCIA },
                onEnviar = { AppHaptics.exito(); registro = RegistroReporte(TipoReporte.ALERTA, Date()) }
            )
        }
    }

    DisposableEffect(Unit) { onDispose { tareaDireccion?.cancel() } }

    llamada?.let { linea ->
        val numero = if (linea == LineaAyuda.CONTACTO) ContactoEmergencia.telefonoValido(PreferenciasPerfilStore.emergenciaNumero) else linea.numero
        val mensaje = linea.mensajeConfirmacion
            ?: listOf(PreferenciasPerfilStore.emergenciaNombre.trim(), numero.orEmpty()).filter { it.isNotEmpty() }.joinToString("\n")
        AlertDialog(onDismissRequest = { llamada = null },
            title = { Text(linea.tituloLlamar) },
            text = { Text(mensaje) },
            confirmButton = { TextButton(onClick = { llamada = null; numero?.let { marcarTelefono(contexto, it) } }) { Text(L.t("Llamar", "Call")) } },
            dismissButton = { TextButton(onClick = { llamada = null }) { Text(L.t("Cancelar", "Cancel")) } })
    }
}

private data class DatoResumen(val id: String, val icono: ImageVector, val texto: String)

private fun resumenAlerta(reporte: ReporteSeguridad, direccion: String?, buscando: Boolean): List<DatoResumen> {
    val incidente = reporte.incidente ?: return emptyList()
    val datos = mutableListOf(DatoResumen("incidente", incidente.icono, incidente.titulo))
    reporte.objetosReportados.takeIf { it.isNotEmpty() }?.let {
        datos += DatoResumen("objetos", Icons.Filled.ShoppingBag, L.f("Se llevaron: {0}", "Taken: {0}", it.joinToString(", ") { o -> o.titulo }))
    }
    val lugar = reporte.lugar
    val lugarTexto = reporte.lugarDescrito
    if (lugar != null && lugarTexto != null) datos += DatoResumen("lugar", lugar.icono, lugarTexto)
    datos += DatoResumen("momento", Icons.Filled.Schedule, reporte.momento.titulo)
    reporte.coordenada?.let { c ->
        datos += DatoResumen("ubicacion", Icons.Filled.LocationOn,
            direccion ?: if (buscando) L.t("Buscando dirección…", "Looking up address…") else ReporteSeguridad.coordenadasTexto(c))
    }
    if (reporte.anonimo) datos += DatoResumen("anonimo", Icons.Filled.VisibilityOff, L.t("Reporte anónimo", "Anonymous report"))
    return datos
}

//----Formulario de la alerta----

@Composable
private fun FormularioAlerta(
    reporte: ReporteSeguridad,
    onReporte: (ReporteSeguridad) -> Unit,
    descripcion: String,
    onDescripcion: (String) -> Unit,
    direccion: String?,
    buscandoDireccion: Boolean,
    onUbicacion: (LatLng?) -> Unit,
    onLlamar: (LineaAyuda) -> Unit,
    onCancelar: () -> Unit,
    onAbrirCambios: () -> Unit,
    onSugerencia: () -> Unit,
    onEnviar: () -> Unit
) {
    val foco = LocalFocusManager.current
    Column(Modifier.fillMaxSize()) {
        BarraHoja(L.t("Reportar incidente", "Report an incident"), accion = L.t("Cancelar", "Cancel"), onAccion = onCancelar)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                // Un toque fuera del campo cierra el teclado.
                .pointerInput(Unit) { detectTapGestures { foco.clearFocus() } }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(L.t("Tu reporte ayuda a otros estudiantes", "Your report helps other students"), style = BodySm,
                    color = OnSurfaceVariant, modifier = Modifier.weight(1f))
                Box(Modifier.size(44.dp).background(SuperficieAgrupada, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Campaign, null, tint = AcentoInterfaz)
                }
            }
            // Otros reportes, cada uno con su formulario.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilaAcceso(Icons.Filled.AltRoute, L.t("Cambios de ruta, obras o tráfico", "Route changes, roadworks or traffic"), onAbrirCambios)
                FilaAcceso(Icons.Filled.Lightbulb, L.t("Sugerencia o comentario", "Suggestion or comment"), onSugerencia)
            }
            SeccionReporteSeguridad(reporte, onReporte, direccion, buscandoDireccion, onUbicacion, onLlamar)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                reporte.incidente?.let { Text(it.guiaDescripcion, style = BodySm, color = OnSurfaceVariant) }
                CampoDescripcionDictada(descripcion, onDescripcion,
                    placeholder = reporte.incidente?.placeholder ?: L.t("Cuenta qué pasó con tus palabras…", "Tell us what happened in your own words…"),
                    limite = MAX_CARACTERES, opcional = true)
            }
            FilaAnonimo(reporte.anonimo) { onReporte(reporte.copy(anonimo = it)) }
        }
        BotonEnviarReporte(L.t("Enviar reporte", "Send report"), reporte.incidente != null,
            L.t("Elige qué pasó para enviar.", "Choose what happened to send."), onEnviar)
    }
}

//----Sugerencia o comentario----

/// Lo que no es un incidente: ideas para el servicio o cualquier otra cosa.
@Composable
private fun FormularioSugerencia(texto: String, onTexto: (String) -> Unit, onVolver: () -> Unit, onEnviar: () -> Unit) {
    val foco = LocalFocusManager.current
    Column(Modifier.fillMaxSize()) {
        BarraHoja(L.t("Sugerencia o comentario", "Suggestion or comment"), onVolver = onVolver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .pointerInput(Unit) { detectTapGestures { foco.clearFocus() } }.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Text(L.t("Propón mejoras (frecuencias, limpieza, nuevos paraderos o precios justos) o cuéntanos otra cosa que debamos saber.",
                "Suggest improvements (frequency, cleanliness, new stops or fair fares) or tell us anything else we should know."),
                style = BodySm, color = OnSurfaceVariant)
            CampoDescripcionDictada(texto, onTexto,
                placeholder = L.t("Ej. La línea B debería pasar más seguido…", "e.g. Line B should run more often…"),
                limite = MAX_CARACTERES,
                sugerencias = listOf(L.t("Más frecuencia", "More frequency"), L.t("Nuevo paradero", "New stop"), L.t("Mejor limpieza", "Better cleanliness")))
        }
        BotonEnviarReporte(L.t("Enviar sugerencia", "Send suggestion"), texto.isNotBlank(),
            L.t("Escribe o dicta tu sugerencia para enviar.", "Type or dictate your suggestion to send."), onEnviar)
    }
}

//----Campos de la alerta (SeccionReporteSeguridad de iOS)----
// Solo «¿Qué pasó?» es obligatorio. Quien acaba de sufrir un robo puede enviar
// el reporte con un toque; la ubicación y el resto suman detalle.

@Composable
private fun SeccionReporteSeguridad(
    reporte: ReporteSeguridad,
    onReporte: (ReporteSeguridad) -> Unit,
    direccion: String?,
    buscandoDireccion: Boolean,
    onUbicacion: (LatLng?) -> Unit,
    onLlamar: (LineaAyuda) -> Unit
) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var buscandoUbicacion by remember { mutableStateOf(false) }
    var errorUbicacion by remember { mutableStateOf<String?>(null) }
    var mostrarMapa by remember { mutableStateOf(false) }
    var intentoUbicacion by remember { mutableIntStateOf(0) }
    val textoGrande = LocalDensity.current.fontScale >= 1.5f

    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
        // Primero lo urgente: si la persona sigue en peligro, reportar puede esperar.
        Surface(onClick = { AppHaptics.impacto(medio = true); onLlamar(LineaAyuda.POLICIA) },
            shape = RoundedCornerShape(16.dp), color = ErrorContainer, contentColor = OnErrorContainer,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clearAndSetSemantics {
                contentDescription = L.t("Llamar al 105 emergencias", "Call emergency services at 105")
                stateDescription = L.t("¿Estás en peligro ahora?", "Are you in danger right now?")
                role = Role.Button
            }) {
            val contenido: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).background(OnErrorContainer.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Phone, null, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f, fill = !textoGrande)) {
                        Text(L.t("¿Estás en peligro ahora?", "Are you in danger right now?"), style = BodySmMedium)
                        Text(L.t("Llama a la Policía al 105.", "Call the police at 105."), style = BodyXs)
                    }
                }
            }
            val botonLlamar: @Composable () -> Unit = {
                Text(L.t("Llamar", "Call"), style = BodySmMedium, color = ErrorContainer,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(OnErrorContainer).padding(horizontal = 16.dp, vertical = 8.dp))
            }
            if (textoGrande) Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { contenido(); botonLlamar() }
            else Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { contenido() }; botonLlamar()
            }
        }

        // ¿Qué pasó?
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Encabezado(L.t("¿Qué pasó?", "What happened?"))
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada).selectableGroup()) {
                IncidenteSeguridad.entries.forEachIndexed { i, incidente ->
                    val elegido = reporte.incidente == incidente
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .selectable(selected = elegido, role = Role.RadioButton) {
                            if (!elegido) { AppHaptics.seleccion(); onReporte(reporte.copy(incidente = incidente)) }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(incidente.icono, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text(incidente.titulo, style = BodyMd, color = OnSurface)
                            Text(incidente.detalle, style = BodyXs, color = OnSurfaceVariant)
                        }
                        Icon(Icons.Filled.Check, null, tint = if (elegido) AcentoInterfaz else Color.Transparent)
                    }
                    if (i < IncidenteSeguridad.entries.lastIndex) HorizontalDivider(Modifier.padding(start = 56.dp), color = OutlineVariant.copy(alpha = .4f))
                }
            }
        }

        // ¿Qué te quitaron? Solo en un robo; selección múltiple.
        if (reporte.incidente == IncidenteSeguridad.ROBO) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Encabezado(L.t("¿Qué te quitaron?", "What was taken?"), opcional = true)
            val columnas = if (textoGrande) 1 else 2
            ObjetoRobado.entries.chunked(columnas).forEach { fila ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { objeto ->
                        val marcado = objeto in reporte.objetos
                        Row(Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (marcado) PrimaryFill else SuperficieAgrupada)
                            .toggleable(marcado, role = Role.Checkbox) {
                                AppHaptics.seleccion()
                                onReporte(reporte.copy(objetos = if (marcado) reporte.objetos - objeto else reporte.objetos + objeto))
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(if (marcado) Icons.Filled.CheckCircle else objeto.icono, null,
                                tint = if (marcado) OnPrimaryFill else AcentoInterfaz, modifier = Modifier.size(22.dp))
                            Text(objeto.titulo, style = if (marcado) BodySmMedium else BodySm, color = if (marcado) OnPrimaryFill else OnSurface)
                        }
                    }
                    if (fila.size < columnas) Spacer(Modifier.weight(1f))
                }
            }
        }

        // ¿Dónde y cuándo?
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Encabezado(L.t("¿Dónde y cuándo?", "Where and when?"))
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)) {
                FilaMenu(L.t("Lugar", "Place"), reporte.lugar?.titulo ?: L.t("Elegir", "Choose"), pendiente = reporte.lugar == null,
                    opciones = LugarIncidente.entries.map { it.titulo to it.icono }) { i ->
                    AppHaptics.seleccion(); onReporte(reporte.copy(lugar = LugarIncidente.entries[i]))
                }
                if (reporte.lugar == LugarIncidente.MICRO) {
                    HorizontalDivider(Modifier.padding(start = 16.dp), color = OutlineVariant.copy(alpha = .4f))
                    // La línea o la placa ayudan a identificar el micro en la denuncia.
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.DirectionsBus, null, tint = AcentoInterfaz)
                        TextField(reporte.detalleMicro, { onReporte(reporte.copy(detalleMicro = it.take(ReporteSeguridad.MAX_DETALLE_MICRO))) },
                            placeholder = { Text(L.t("Línea o placa del micro (opcional)", "Bus line or plate (optional)"), style = BodyMd) },
                            singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                            modifier = Modifier.weight(1f))
                    }
                }
                HorizontalDivider(Modifier.padding(start = 16.dp), color = OutlineVariant.copy(alpha = .4f))
                FilaMenu(L.t("Cuándo", "When"), reporte.momento.titulo, opciones = MomentoIncidente.entries.map { it.titulo to null }) { i ->
                    AppHaptics.seleccion(); onReporte(reporte.copy(momento = MomentoIncidente.entries[i]))
                }
                HorizontalDivider(Modifier.padding(start = 16.dp), color = OutlineVariant.copy(alpha = .4f))
                val coordenada = reporte.coordenada
                when {
                    coordenada != null -> UbicacionMarcada(coordenada, direccion, buscandoDireccion,
                        onEditar = { AppHaptics.seleccion(); mostrarMapa = true },
                        onQuitar = { AppHaptics.impacto(); onUbicacion(null) })
                    buscandoUbicacion -> Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(L.t("Buscando tu ubicación…", "Finding your location…"), style = BodyMd, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
                        TextButton(onClick = { intentoUbicacion++; buscandoUbicacion = false }) { Text(L.t("Cancelar", "Cancel")) }
                    }
                    else -> {
                        FilaAccion(Icons.Filled.MyLocation, L.t("Usar mi ubicación actual", "Use my current location"), navega = false) {
                            AppHaptics.seleccion()
                            errorUbicacion = null
                            if (!LocationService.estaAutorizado) {
                                errorUbicacion = L.t("Permite el acceso a tu ubicación en Ajustes o marca el lugar en el mapa.",
                                    "Allow location access in Settings or mark the place on the map.")
                                return@FilaAccion
                            }
                            buscandoUbicacion = true
                            val intento = ++intentoUbicacion
                            UbicacionUnaVez.solicitar(contexto, scope) { punto ->
                                if (intento != intentoUbicacion) return@solicitar
                                buscandoUbicacion = false
                                if (punto != null) onUbicacion(punto)
                                else errorUbicacion = L.t("No pudimos obtener tu ubicación. Márcala en el mapa.", "We couldn't get your location. Mark it on the map.")
                            }
                        }
                        HorizontalDivider(Modifier.padding(start = 52.dp), color = OutlineVariant.copy(alpha = .4f))
                        FilaAccion(Icons.Filled.Map, L.t("Marcar en el mapa", "Mark on the map"), navega = true) {
                            AppHaptics.seleccion(); mostrarMapa = true
                        }
                    }
                }
            }
            errorUbicacion?.let { Text(it, style = BodyXs, color = AppError) }
        }
    }

    if (mostrarMapa) MapaUbicacionPicker(
        inicial = reporte.coordenada,
        onConfirmar = { punto -> errorUbicacion = null; onUbicacion(punto) },
        onCerrar = { mostrarMapa = false }
    )
    DisposableEffect(Unit) { onDispose { intentoUbicacion++ } }
}

@Composable
private fun UbicacionMarcada(coordenada: LatLng, direccion: String?, buscando: Boolean, onEditar: () -> Unit, onQuitar: () -> Unit) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Tocar el mapa vuelve a abrir el selector para ajustar el punto.
        if (com.example.rutautpnative.data.google.ServiciosGoogle.mapaConfigurado) key(coordenada) {
            val camara = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(coordenada, 16f) }
            Box(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp))) {
                GoogleMap(modifier = Modifier.matchParentSize(), cameraPositionState = camara,
                    googleMapOptionsFactory = { GoogleMapOptions().liteMode(true) },
                    uiSettings = MapUiSettings(zoomControlsEnabled = false, scrollGesturesEnabled = false, zoomGesturesEnabled = false,
                        rotationGesturesEnabled = false, tiltGesturesEnabled = false, mapToolbarEnabled = false)) {
                    TemaMapa()
                    Marker(state = rememberMarkerState(position = coordenada), title = L.t("Lugar del incidente", "Incident location"))
                }
                Box(Modifier.matchParentSize().clickable(onClickLabel = L.t("Editar ubicación en el mapa", "Edit location on map"), onClick = onEditar))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (buscando) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            else Icon(Icons.Filled.LocationOn, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
            Text(if (buscando) L.t("Buscando dirección…", "Looking up address…") else direccion ?: ReporteSeguridad.coordenadasTexto(coordenada),
                style = BodySm, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = onQuitar, modifier = Modifier.semantics { contentDescription = L.t("Quitar ubicación", "Remove location") }) {
                Text(L.t("Quitar", "Remove"), style = BodySmMedium, color = AppError)
            }
        }
    }
}

//----Confirmación (ReporteRegistradoView de iOS)----

@Composable
private fun ReporteRegistrado(
    resumen: List<DatoResumen>,
    pasos: List<PasoSeguridad>,
    textoCompartir: String?,
    alLlamar: (LineaAyuda) -> Unit,
    alTerminar: () -> Unit
) {
    val contexto = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(56.dp))
                // TalkBack anuncia el cambio: el contenido de la hoja cambió por completo.
                Text(L.t("Reporte registrado", "Report recorded"), style = HeadlineMd, color = OnSurface,
                    modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                Text(L.t("Gracias por colaborar. En esta versión de prueba el reporte no se envía a ningún servidor.",
                    "Thanks for helping. In this trial version the report isn't sent to any server."),
                    style = BodySm, color = OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            if (resumen.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Encabezado(L.t("Tu reporte", "Your report"))
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)) {
                    resumen.forEachIndexed { i, dato ->
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(dato.icono, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                            Text(dato.texto, style = BodySm, color = OnSurface, modifier = Modifier.weight(1f))
                        }
                        if (i < resumen.lastIndex) HorizontalDivider(Modifier.padding(start = 52.dp), color = OutlineVariant.copy(alpha = .4f))
                    }
                }
                textoCompartir?.let { texto ->
                    OutlinedButton(onClick = {
                        val enviar = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
                        runCatching { contexto.startActivity(Intent.createChooser(enviar, L.t("Compartir reporte", "Share report"))) }
                    }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                        Text(L.t("Compartir reporte", "Share report"), style = BodyMdMedium)
                    }
                    Text(L.t("Sirve para la denuncia o para avisar a alguien de confianza.", "Useful for a police report or to tell someone you trust."),
                        style = BodyXs, color = OnSurfaceVariant)
                }
            }
            if (pasos.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Encabezado(L.t("Qué hacer ahora", "What to do now"))
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)) {
                    pasos.forEachIndexed { i, paso ->
                        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(paso.icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(paso.titulo, style = BodyMdMedium, color = OnSurface, modifier = Modifier.semantics { heading() })
                                Text(paso.detalle, style = BodySm, color = OnSurfaceVariant)
                                paso.llamada?.let { linea ->
                                    val tinta = if (linea == LineaAyuda.CONTACTO) AcentoInterfaz else AppError
                                    OutlinedButton(onClick = { AppHaptics.impacto(medio = true); alLlamar(linea) }, shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tinta),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, tinta), modifier = Modifier.padding(top = 6.dp)) {
                                        Icon(Icons.Filled.Phone, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                                        Text(linea.tituloLlamar, style = BodySmMedium)
                                    }
                                }
                            }
                        }
                        if (i < pasos.lastIndex) HorizontalDivider(Modifier.padding(start = 52.dp), color = OutlineVariant.copy(alpha = .4f))
                    }
                }
            }
        }
        Surface(color = AppSurface, shadowElevation = 2.dp) {
            Button(onClick = alTerminar, shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 54.dp)) {
                Text(L.t("Listo", "Done"), style = HeadlineXs)
            }
        }
    }
}

//----Piezas comunes----

@Composable
private fun BarraHoja(titulo: String, accion: String? = null, onAccion: () -> Unit = {}, onVolver: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onVolver != null) IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L.t("Volver", "Back")) }
        else if (accion != null) TextButton(onClick = onAccion) { Text(accion) }
        Text(titulo, style = HeadlineXs, color = OnSurface, modifier = Modifier.weight(1f).semantics { heading() },
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        // Equilibra el título con el botón de la izquierda.
        Spacer(Modifier.width(if (onVolver != null) 48.dp else 72.dp))
    }
}

@Composable
private fun Encabezado(texto: String, opcional: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texto, style = HeadlineXs, color = OnSurface, modifier = Modifier.semantics { heading() })
        if (opcional) Text(L.t("Opcional", "Optional"), style = BodyXs, color = OnSurfaceVariant)
    }
}

@Composable
private fun FilaAcceso(icono: ImageVector, titulo: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)
        .clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AcentoInterfaz)
        Text(titulo, style = BodyMdMedium, color = OnSurface, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant)
    }
}

@Composable
private fun FilaAccion(icono: ImageVector, titulo: String, navega: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AcentoInterfaz)
        Text(titulo, style = BodyMd, color = if (navega) OnSurface else AcentoInterfaz, modifier = Modifier.weight(1f))
        if (navega) Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant)
    }
}

/** Fila cuyo valor se elige en un menú (FilaMenuFormulario de iOS). */
@Composable
private fun FilaMenu(titulo: String, valor: String, pendiente: Boolean = false, opciones: List<Pair<String, ImageVector?>>, onElegir: (Int) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.DropdownList) { abierto = true }
            .clearAndSetSemantics { contentDescription = titulo; stateDescription = valor; role = Role.DropdownList }
            .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
            Text(valor, style = BodyMd, color = if (pendiente) OnSurfaceVariant else AcentoInterfaz)
            Icon(Icons.Filled.UnfoldMore, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEachIndexed { i, (texto, icono) ->
                DropdownMenuItem(text = { Text(texto) }, leadingIcon = icono?.let { { Icon(it, null) } },
                    onClick = { abierto = false; onElegir(i) })
            }
        }
    }
}

/** Interruptor para que el reporte no muestre el nombre de quien lo envía. */
@Composable
private fun FilaAnonimo(anonimo: Boolean, onCambio: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)
        .toggleable(anonimo, role = Role.Switch, onValueChange = onCambio).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(L.t("Reportar de forma anónima", "Report anonymously"), style = BodyMd, color = OnSurface)
            Text(L.t("Otros estudiantes no verán tu nombre.", "Other students won't see your name."), style = BodyXs, color = OnSurfaceVariant)
        }
        Switch(checked = anonimo, onCheckedChange = null)
    }
}

@Composable
private fun BotonEnviarReporte(titulo: String, habilitado: Boolean, pista: String, onEnviar: () -> Unit) {
    Surface(color = AppSurface, shadowElevation = 2.dp) {
        Button(onClick = onEnviar, enabled = habilitado, shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill,
                disabledContainerColor = SurfaceContainerHigh, disabledContentColor = OnSurfaceVariant),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 54.dp)
                .semantics { if (!habilitado) stateDescription = pista }) {
            Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(titulo, style = HeadlineXs)
        }
    }
}
