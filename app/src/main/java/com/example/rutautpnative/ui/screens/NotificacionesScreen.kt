package com.example.rutautpnative.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.LineasGuardadasStore
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.PreferenciasPerfilStore
import com.example.rutautpnative.data.notificaciones.*
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID

//----Notificaciones (NotificacionesView de iOS)----
// Inicio con el interruptor general y un resumen por categoría; cada categoría
// abre su página con sus controles y su agenda. Las horas se eligen con un
// reloj, no escribiéndolas. La configuración guardada se conserva.

private enum class PaginaAvisos { INICIO, RECORDATORIO, EDITAR_RECORDATORIO, DIARIOS, CAMBIOS, SILENCIOS, INFO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificacionesScreen(onCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val servicio = NotificacionesService
    val config = servicio.configuracion
    val lugares by LugaresStore.observar().collectAsState(initial = emptyList())
    val lineas by LineasGuardadasStore.observar().collectAsState(initial = emptyList())
    var permitido by remember { mutableStateOf(servicio.permitido(ctx)) }
    var pagina by remember { mutableStateOf(PaginaAvisos.INICIO) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var confirmarEliminar by remember { mutableStateOf(false) }
    var pausaPersonalizada by remember { mutableStateOf(false) }
    var menuPausa by remember { mutableStateOf(false) }
    // Todo lo que depende de la hora se actualiza cada minuto.
    val ahoraMs by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
    val ahora = Instant.ofEpochMilli(ahoraMs)
    val zona = ZoneId.systemDefault()
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitido = servicio.permitido(ctx); servicio.refrescar()
    }
    // La sede elegida va primero (fc8563a de iOS).
    val destinos = com.example.rutautpnative.model.destinosRecordatorio(
        lugares, com.example.rutautpnative.data.gtfs.TransporteApp.sedeSeleccionada, config.recordatorio?.destinoID)
    val destinoActual = config.recordatorio?.let { r -> destinos.firstOrNull { it.first == r.destinoID } }
    val fechasRecordatorio = if (destinoActual != null) ProgramadorRecordatorios.fechas(config, ahora, zona) else emptyList()
    val fechasDiarias = ProgramadorRecordatorios.diarios(config, ahora, zona).map { it.fecha }
    val activadas = PreferenciasPerfilStore.notificaciones

    fun guardar(nueva: ConfiguracionNotificaciones): Boolean {
        val ok = servicio.guardar(nueva)
        mensaje = if (ok) null else L.t("No se pudieron guardar los ajustes.", "Could not save settings.")
        return ok
    }
    fun activar(valor: Boolean) {
        PreferenciasPerfilStore.establecerNotificaciones(valor)
        if (valor && Build.VERSION.SDK_INT >= 33 && !permitido) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        servicio.refrescar()
    }
    fun abrirAjustesAndroid() {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
    }

    val titulo = when (pagina) {
        PaginaAvisos.INICIO -> L.t("Notificaciones", "Notifications")
        PaginaAvisos.RECORDATORIO, PaginaAvisos.EDITAR_RECORDATORIO -> L.t("Recordatorio de viaje", "Trip reminder")
        PaginaAvisos.DIARIOS -> L.t("Avisos del día", "Daily notifications")
        PaginaAvisos.CAMBIOS -> L.t("Cambios de ruta", "Route changes")
        PaginaAvisos.SILENCIOS -> L.t("Días y horas de silencio", "Quiet days and hours")
        PaginaAvisos.INFO -> L.t("Cómo funcionan los avisos", "How notifications work")
    }
    fun volver() {
        pagina = if (pagina == PaginaAvisos.EDITAR_RECORDATORIO) PaginaAvisos.RECORDATORIO else PaginaAvisos.INICIO
    }

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBackground) {
        BackHandler(pagina != PaginaAvisos.INICIO) { volver() }
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            if (pagina != PaginaAvisos.INICIO) IconButton(onClick = ::volver, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, L.t("Volver", "Back"), tint = AcentoInterfaz)
            }
            Text(titulo, style = HeadlineXs, color = OnSurface, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 88.dp).then(recordarFocoDeTitulo(pagina)))
            TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text(L.t("Cerrar", "Close"), style = BodyMdMedium, color = AcentoInterfaz)
            }
        }
        // Alto completo, como .large de iOS en las hojas del menú lateral.
        Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            if (servicio.datosInvalidos) Text(L.t("Los ajustes guardados no se pueden leer. Se conservan sin sobrescribirlos.",
                "Saved settings cannot be read. They are preserved without being overwritten."), color = AppError, style = BodySm)
            when (pagina) {
                PaginaAvisos.INICIO -> {
                    SeccionMenu {
                        FilaInterruptorAvisos(Icons.Filled.Notifications, L.t("Recibir notificaciones", "Receive notifications"),
                            servicio.resumen(ctx, ahora), activadas, !servicio.datosInvalidos, ::activar)
                        if (!permitido) {
                            DivisorSeccion(52)
                            // Sin permiso de Android: pedirlo o, si ya se negó, ir a sus ajustes.
                            FilaPreferencia(Icons.Filled.OpenInNew, if (Build.VERSION.SDK_INT >= 33) L.t("Permitir notificaciones", "Allow notifications")
                                else L.t("Abrir ajustes de Android", "Open Android settings"), flecha = false) {
                                if (Build.VERSION.SDK_INT >= 33) permiso.launch(Manifest.permission.POST_NOTIFICATIONS) else abrirAjustesAndroid()
                            }
                        }
                    }
                    servicio.error?.let { error ->
                        SeccionMenu {
                            Text(error, color = AppError, style = BodySm, modifier = Modifier.padding(16.dp))
                            DivisorSeccion()
                            FilaPreferencia(Icons.Filled.Refresh, L.t("Reintentar", "Try again"), flecha = false) { servicio.refrescar() }
                        }
                    }
                    SeccionMenu(cabecera = L.t("Tus avisos", "Your notifications")) {
                        FilaPreferencia(Icons.Filled.Schedule, L.t("Recordatorio de viaje", "Trip reminder"),
                            detalle = when {
                                servicio.datosInvalidos -> L.t("Revisa tus ajustes", "Check your settings")
                                config.recordatorio == null -> L.t("Hora, días y destino", "Time, days and destination")
                                destinoActual == null -> L.t("Revisa el destino", "Check the destination")
                                else -> destinoActual.second + " · " + horaTexto(config.recordatorio.minutoDelDia)
                            }) { pagina = PaginaAvisos.RECORDATORIO }
                        DivisorSeccion(52)
                        FilaPreferencia(Icons.Filled.WbSunny, L.t("Avisos del día", "Daily notifications"),
                            detalle = if (config.diariosActivos) textoCantidad(config.cantidadDiaria) else L.t("Desactivados", "Off")) { pagina = PaginaAvisos.DIARIOS }
                        DivisorSeccion(52)
                        FilaPreferencia(Icons.Filled.AltRoute, L.t("Cambios de ruta", "Route changes"), detalle = resumenPush()) { pagina = PaginaAvisos.CAMBIOS }
                    }
                    SeccionMenu(cabecera = L.t("Preferencias", "Preferences")) {
                        // Pausa: opciones rápidas, fecha a elección o hasta reactivarlas.
                        val pausada = config.pausaHasta?.takeIf { it > ahoraMs }
                        Box {
                            FilaPreferencia(Icons.Filled.Pause, L.t("Pausar avisos", "Pause notifications"),
                                detalle = pausada?.let(::fechaTexto) ?: L.t("Sin pausa", "Not paused"), flecha = false,
                                onClick = if (activadas && !servicio.datosInvalidos) ({ menuPausa = true }) else null,
                                final = { Icon(Icons.Filled.ExpandMore, null, tint = OnSurfaceVariant) })
                            DropdownMenu(expanded = menuPausa, onDismissRequest = { menuPausa = false }) {
                                fun pausar(hasta: Instant) { menuPausa = false; guardar(config.copy(pausaHasta = hasta.toEpochMilli())) }
                                DropdownMenuItem(text = { Text(L.t("Pausar 1 hora", "Pause for 1 hour")) }, onClick = { pausar(Instant.now().plusSeconds(3600)) })
                                listOf(8, 24).forEach { horas ->
                                    DropdownMenuItem(text = { Text(L.f("Pausar {0} horas", "Pause for {0} hours", horas.toString())) },
                                        onClick = { pausar(Instant.now().plusSeconds(horas * 3600L)) })
                                }
                                listOf(3, 7).forEach { dias ->
                                    DropdownMenuItem(text = { Text(L.f("Pausar {0} días", "Pause for {0} days", dias.toString())) },
                                        onClick = { pausar(Instant.now().atZone(zona).plusDays(dias.toLong()).toInstant()) })
                                }
                                DropdownMenuItem(text = { Text(L.t("Elegir fecha y hora", "Choose date and time")) },
                                    onClick = { menuPausa = false; pausaPersonalizada = true })
                                DropdownMenuItem(text = { Text(L.t("Hasta que vuelva a activarlas", "Until I turn them on again")) },
                                    onClick = { menuPausa = false; activar(false) })
                            }
                        }
                        if (activadas && pausada != null) {
                            DivisorSeccion(52)
                            FilaPreferencia(Icons.Filled.PlayArrow, L.t("Reactivar ahora", "Resume now"), flecha = false) { guardar(config.copy(pausaHasta = null)) }
                        } else if (!activadas) {
                            DivisorSeccion(52)
                            FilaPreferencia(Icons.Filled.PlayArrow, L.t("Reactivar notificaciones", "Turn notifications back on"), flecha = false) {
                                if (config.pausaHasta != null) guardar(config.copy(pausaHasta = null)); activar(true)
                            }
                        }
                        DivisorSeccion(52)
                        FilaPreferencia(Icons.Filled.Bedtime, L.t("Días y horas de silencio", "Quiet days and hours"), detalle = resumenSilencios(config)) {
                            pagina = PaginaAvisos.SILENCIOS
                        }
                        DivisorSeccion(52)
                        FilaInterruptorAvisos(Icons.Filled.VolumeUp, L.t("Sonido", "Sound"), null, config.sonido, !servicio.datosInvalidos) {
                            guardar(config.copy(sonido = it))
                        }
                    }
                    SeccionMenu(pie = L.t("Android puede retrasar los avisos para ahorrar batería. Los horarios del catálogo son referencias, no llegadas en vivo.",
                        "Android may delay notifications to save battery. Catalog timetables are references, not live arrivals.")) {
                        FilaPreferencia(Icons.Filled.NotificationsActive, L.t("Probar notificación", "Test notification"),
                            detalle = L.t("Aviso local en 5 segundos", "Local notification in 5 seconds"), flecha = false,
                            onClick = if (permitido && activadas) ({ servicio.mostrar(ctx, null, null, prueba = true) }) else null)
                        DivisorSeccion(52)
                        FilaPreferencia(Icons.Outlined.Info, L.t("Cómo funcionan los avisos", "How notifications work")) { pagina = PaginaAvisos.INFO }
                    }
                }

                PaginaAvisos.RECORDATORIO -> {
                    val recordatorio = config.recordatorio
                    SeccionMenu(pie = if (recordatorio == null) L.t("Hora, días y destino. Tú eliges.", "Time, days and destination. Your choice.") else null) {
                        if (recordatorio != null) {
                            DatoAviso(L.t("Destino", "Destination"), destinoActual?.second ?: L.t("Destino no disponible", "Destination unavailable"))
                            DivisorSeccion()
                            DatoAviso(L.t("Hora de salida", "Departure time"), horaTexto(recordatorio.minutoDelDia))
                            DivisorSeccion()
                            DatoAviso(L.t("Días de salida", "Departure days"), resumenDias(recordatorio.dias))
                            if (destinoActual == null) Text(L.t("Elige otro destino para reanudar este recordatorio.", "Choose another destination to resume this reminder."),
                                style = BodyXs, color = AppError, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                            DivisorSeccion()
                            FilaPreferencia(Icons.Filled.Edit, L.t("Editar recordatorio", "Edit reminder"), flecha = false) { pagina = PaginaAvisos.EDITAR_RECORDATORIO }
                        } else FilaPreferencia(Icons.Filled.AddCircle, L.t("Crear recordatorio", "Create reminder"), flecha = false,
                            onClick = if (!servicio.datosInvalidos) ({ pagina = PaginaAvisos.EDITAR_RECORDATORIO }) else null)
                    }
                    SeccionAgenda(fechasRecordatorio, ahora)
                    if (activadas && permitido && destinoActual != null && fechasRecordatorio.none { it > ahora }) {
                        Text(L.t("No hay fechas programadas. Revisa los días y horarios de silencio.", "There are no scheduled dates. Check quiet days and hours."), style = BodySm)
                    }
                    if (recordatorio != null) SeccionMenu {
                        Text(L.t("Eliminar recordatorio", "Delete reminder"), style = BodyMd, color = AppError,
                            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { confirmarEliminar = true }.padding(16.dp))
                    }
                }

                PaginaAvisos.EDITAR_RECORDATORIO -> EditorRecordatorio(config, destinos) { nuevo ->
                    if (guardar(config.copy(recordatorio = nuevo))) pagina = PaginaAvisos.RECORDATORIO
                }

                PaginaAvisos.DIARIOS -> {
                    SeccionMenu(pie = L.t("Consejos generales, en un horario al azar.", "General tips, at a random time.")) {
                        FilaInterruptorAvisos(null, L.t("Avisos diarios aleatorios", "Random daily notifications"), null, config.diariosActivos,
                            !servicio.datosInvalidos) { activo ->
                            guardar(config.copy(diariosActivos = activo))
                            if (activo && Build.VERSION.SDK_INT >= 33 && !permitido) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (config.diariosActivos) {
                        SeccionMenu(cabecera = L.t("Horario y cantidad", "Time and frequency")) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(textoCantidad(config.cantidadDiaria), style = BodyMd, color = OnSurface)
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    (1..3).forEach { cantidad ->
                                        SegmentedButton(selected = config.cantidadDiaria == cantidad,
                                            onClick = { guardar(config.copy(cantidadDiaria = cantidad)) },
                                            enabled = config.finDiario - config.inicioDiario >= cantidad,
                                            shape = SegmentedButtonDefaults.itemShape(cantidad - 1, 3)) { Text("$cantidad") }
                                    }
                                }
                            }
                            DivisorSeccion()
                            SelectorHora(L.t("Desde", "From"), config.inicioDiario) { inicio ->
                                if (config.finDiario - inicio >= config.cantidadDiaria) guardar(config.copy(inicioDiario = inicio))
                                else mensaje = L.t("La franja debe terminar después de empezar.", "The window must end after it starts.")
                            }
                            DivisorSeccion()
                            SelectorHora(L.t("Hasta", "Until"), config.finDiario) { fin ->
                                if (fin - config.inicioDiario >= config.cantidadDiaria) guardar(config.copy(finDiario = fin))
                                else mensaje = L.t("La franja debe terminar después de empezar.", "The window must end after it starts.")
                            }
                        }
                        SeccionAgenda(fechasDiarias, ahora)
                        if (!activadas) Text(L.t("Activa las notificaciones para recibir los avisos diarios.", "Turn on notifications to receive daily notifications."), style = BodySm)
                        else if (permitido && fechasDiarias.none { it > ahora }) Text(L.t("Sin avisos programados. Revisa la franja y los silencios.", "No notifications scheduled. Check the window and quiet settings."), style = BodySm)
                    }
                }

                PaginaAvisos.CAMBIOS -> {
                    SeccionMenu(pie = L.t("Reportes de la comunidad sobre tus líneas guardadas.", "Community reports about your saved lines.")) {
                        FilaInterruptorAvisos(null, L.t("Cambios en mis líneas guardadas", "Changes on my saved lines"),
                            PushRutasService.estado.ifBlank { null }, PushRutasService.activadas,
                            PushRutasService.disponible && !servicio.datosInvalidos) { activo ->
                            if (activo && Build.VERSION.SDK_INT >= 33 && !permitido) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                            PushRutasService.cambiar(activo)
                        }
                    }
                    SeccionMenu {
                        Text(if (lineas.isEmpty()) L.t("Guarda una línea para recibir sus cambios de ruta.", "Save a line to receive its route changes.")
                            else L.f("Líneas guardadas: {0}", "Saved lines: {0}", lineas.size.toString()),
                            style = BodyMd, color = OnSurface, modifier = Modifier.padding(16.dp))
                        if (PushRutasService.disponible) {
                            DivisorSeccion()
                            FilaPreferencia(Icons.Filled.Sync, L.t("Sincronizar ahora", "Sync now"), flecha = false) { PushRutasService.sincronizar() }
                        }
                    }
                }

                PaginaAvisos.SILENCIOS -> {
                    SeccionMenu(cabecera = L.t("Días sin avisos", "Days without notifications"),
                        pie = L.t("Los días marcados quedan silenciados cada semana.", "Selected days are muted every week.")) {
                        SeleccionDias(config.diasSilencio, !servicio.datosInvalidos) { guardar(config.copy(diasSilencio = it)) }
                    }
                    SeccionMenu(cabecera = L.t("Horario de silencio", "Quiet hours"),
                        pie = L.t("Puede cruzar la medianoche. Horas iguales silencian todo el día.", "Can cross midnight. Matching times mute the entire day.")) {
                        FilaInterruptorAvisos(null, L.t("Silenciar por horario", "Mute during quiet hours"), null, config.silencioHorario,
                            !servicio.datosInvalidos) { guardar(config.copy(silencioHorario = it)) }
                        if (config.silencioHorario) {
                            DivisorSeccion()
                            SelectorHora(L.t("Desde", "From"), config.inicioSilencio) { guardar(config.copy(inicioSilencio = it)) }
                            DivisorSeccion()
                            SelectorHora(L.t("Hasta", "Until"), config.finSilencio) { guardar(config.copy(finSilencio = it)) }
                            if (config.inicioSilencio == config.finSilencio) Text(L.t("Silencio todo el día.", "Muted all day."), style = BodyXs,
                                color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                        }
                    }
                }

                PaginaAvisos.INFO -> {
                    listOf(
                        L.t("Recordatorio de viaje", "Trip reminder") to L.t("Los avisos quedan programados hasta la fecha indicada. Abre la app para renovar la agenda.", "Notifications are scheduled until the date shown. Open the app to renew the schedule."),
                        L.t("Avisos del día", "Daily notifications") to L.t("La hora se elige al azar dentro de tu franja. Son recordatorios generales: los avisos de obstrucciones o descuentos concretos necesitan datos confirmados.", "The time is chosen randomly within your window. These are general reminders: notifications about specific obstructions or discounts require confirmed data."),
                        L.t("Cambios de ruta", "Route changes") to L.t("Avisos de la comunidad cuando al menos dos cuentas reportan el mismo cambio. Las pausas, días y horarios también se aplican al envío remoto una vez sincronizados.", "Community notifications when at least two accounts report the same change. Pauses, days and quiet hours also apply to remote delivery once synced."),
                        L.t("Pausas", "Pauses") to L.t("Los avisos omitidos durante una pausa no se acumulan al reactivar.", "Notifications skipped during a pause are not sent when you resume."),
                        L.t("Entrega y sonido", "Delivery and sound") to L.t("Android puede retrasar los avisos para ahorrar batería. Los horarios del catálogo son referencias, no llegadas en vivo.", "Android may delay notifications to save battery. Catalog timetables are references, not live arrivals.")
                    ).forEach { (cabecera, texto) ->
                        SeccionMenu(cabecera = cabecera) { Text(texto, style = BodyMd, color = OnSurface, modifier = Modifier.padding(16.dp)) }
                    }
                    SeccionMenu { FilaPreferencia(Icons.Filled.OpenInNew, L.t("Abrir ajustes de Android", "Open Android settings"), flecha = false) { abrirAjustesAndroid() } }
                }
            }
            mensaje?.let { Text(it, color = AppError, style = BodySm) }
            servicio.error?.takeIf { pagina != PaginaAvisos.INICIO }?.let { Text(it, color = AppError, style = BodySm) }
        }
    }

    if (confirmarEliminar) AlertDialog(onDismissRequest = { confirmarEliminar = false },
        title = { Text(L.t("Eliminar recordatorio", "Delete reminder")) },
        confirmButton = { TextButton(onClick = { confirmarEliminar = false; guardar(config.copy(recordatorio = null)) }) { Text(L.t("Eliminar", "Delete"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmarEliminar = false }) { Text(L.t("Cancelar", "Cancel")) } })

    if (pausaPersonalizada) EditorPausa(config.pausaHasta?.takeIf { it > ahoraMs }, onCancelar = { pausaPersonalizada = false }) { fin ->
        if (guardar(config.copy(pausaHasta = fin))) pausaPersonalizada = false
    }
}

//----Editor del recordatorio (EditorRecordatorioView de iOS)----
@Composable
private fun EditorRecordatorio(config: ConfiguracionNotificaciones, destinos: List<Pair<String, String>>, onGuardar: (RecordatorioViaje) -> Unit) {
    val anterior = config.recordatorio
    var destino by remember { mutableStateOf(anterior?.destinoID ?: destinos.firstOrNull()?.first.orEmpty()) }
    var minuto by remember { mutableIntStateOf(anterior?.minutoDelDia ?: 420) }
    var dias by remember { mutableStateOf(anterior?.dias ?: setOf(2, 3, 4, 5, 6)) }
    SeccionMenu(cabecera = L.t("Destino", "Destination"),
        pie = if (destinos.isEmpty()) L.t("Guarda un lugar o elige tu sede para crear un recordatorio.", "Save a place or choose your workplace to create a reminder.") else null) {
        Column(Modifier.selectableGroup()) {
            destinos.forEachIndexed { i, (id, titulo) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(destino == id, role = Role.RadioButton) { destino = id }
                    .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(titulo, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                    if (destino == id) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz)
                }
                if (i < destinos.lastIndex) DivisorSeccion()
            }
        }
    }
    SeccionMenu(cabecera = L.t("Hora de salida", "Departure time")) { SelectorHora(L.t("Hora de salida", "Departure time"), minuto) { minuto = it } }
    SeccionMenu(cabecera = L.t("Días de salida", "Departure days")) { SeleccionDias(dias, true) { dias = it } }
    Button(onClick = { onGuardar(RecordatorioViaje(anterior?.id ?: UUID.randomUUID().toString(), minuto, dias, destino)) },
        enabled = dias.isNotEmpty() && destinos.any { it.first == destino },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)) {
        Text(L.t("Guardar recordatorio", "Save reminder"), style = BodyMdMedium)
    }
}

//----Pausa con fecha y hora a elección----
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorPausa(actual: Long?, onCancelar: () -> Unit, onConfirmar: (Long) -> Unit) {
    val zona = ZoneId.systemDefault()
    val inicial = Instant.ofEpochMilli(actual ?: (System.currentTimeMillis() + 3_600_000)).atZone(zona)
    var paso by remember { mutableIntStateOf(0) }
    var fecha by remember { mutableStateOf(inicial.toLocalDate()) }
    val estadoFecha = rememberDatePickerState(
        initialSelectedDateMillis = inicial.toLocalDate().atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val dia = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneId.of("UTC")).toLocalDate()
                return !dia.isBefore(LocalDate.now(zona)) && !dia.isAfter(LocalDate.now(zona).plusDays(365))
            }
        })
    val estadoHora = rememberTimePickerState(inicial.hour, inicial.minute, android.text.format.DateFormat.is24HourFormat(LocalContext.current))
    if (paso == 0) DatePickerDialog(onDismissRequest = onCancelar,
        confirmButton = { TextButton(onClick = {
            estadoFecha.selectedDateMillis?.let { fecha = Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate() }
            paso = 1
        }) { Text(L.t("Siguiente", "Next")) } },
        dismissButton = { TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel")) } }) {
        DatePicker(estadoFecha, title = { Text(L.t("Pausar hasta", "Pause until"), modifier = Modifier.padding(start = 24.dp, top = 16.dp)) })
    } else AlertDialog(onDismissRequest = onCancelar,
        title = { Text(L.t("Pausar hasta", "Pause until")) },
        text = { TimePicker(estadoHora) },
        confirmButton = { TextButton(onClick = {
            val fin = fecha.atTime(LocalTime.of(estadoHora.hour, estadoHora.minute)).atZone(zona).toInstant().toEpochMilli()
            if (fin > System.currentTimeMillis()) onConfirmar(fin)
        }) { Text(L.t("Confirmar pausa", "Confirm pause")) } },
        dismissButton = { TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel")) } })
}

//----Piezas----

/** Hora del día elegida con el reloj de Material. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorHora(etiqueta: String, minuto: Int, onCambio: (Int) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { abierto = true }
        .semantics(mergeDescendants = true) { stateDescription = horaTexto(minuto) }
        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(etiqueta, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
        Text(horaTexto(minuto), style = BodyMdMedium, color = AcentoInterfaz,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SurfaceContainerHigh).padding(horizontal = 10.dp, vertical = 6.dp))
    }
    if (abierto) {
        val estado = rememberTimePickerState(minuto / 60, minuto % 60, android.text.format.DateFormat.is24HourFormat(LocalContext.current))
        AlertDialog(onDismissRequest = { abierto = false }, title = { Text(etiqueta) }, text = { TimePicker(estado) },
            confirmButton = { TextButton(onClick = { abierto = false; onCambio(estado.hour * 60 + estado.minute) }) { Text(L.t("Aceptar", "OK")) } },
            dismissButton = { TextButton(onClick = { abierto = false }) { Text(L.t("Cancelar", "Cancel")) } })
    }
}

/** Días de la semana (1 = domingo … 7 = sábado, como Calendar de iOS). */
@Composable
private fun SeleccionDias(elegidos: Set<Int>, habilitado: Boolean, onCambiar: (Set<Int>) -> Unit) {
    val formato = DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag(L.codigo))
    // Lunes primero, como en Perú.
    val orden = listOf(2, 3, 4, 5, 6, 7, 1)
    Column {
        orden.forEachIndexed { i, dia ->
            val nombre = java.time.DayOfWeek.of(if (dia == 1) 7 else dia - 1).let { formato.format(LocalDate.now().with(java.time.temporal.TemporalAdjusters.nextOrSame(it))) }
                .replaceFirstChar { it.titlecase(Locale.forLanguageTag(L.codigo)) }
            val marcado = dia in elegidos
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(marcado, enabled = habilitado, role = Role.Checkbox) { onCambiar(if (marcado) elegidos - dia else elegidos + dia) }
                .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(nombre, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                if (marcado) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz)
            }
            if (i < orden.lastIndex) DivisorSeccion()
        }
    }
}

@Composable
private fun SeccionAgenda(fechas: List<Instant>, ahora: Instant) {
    val primera = fechas.firstOrNull { it > ahora } ?: return
    val ultima = fechas.last()
    SeccionMenu(cabecera = L.t("Agenda", "Schedule"), pie = L.t("Abre la app para renovar la agenda.", "Open the app to renew the schedule.")) {
        DatoAviso(L.t("Próximo aviso", "Next notification"), fechaTexto(primera.toEpochMilli()))
        DivisorSeccion()
        DatoAviso(L.t("Programado hasta", "Scheduled until"), fechaTexto(ultima.toEpochMilli()))
    }
}

@Composable
private fun DatoAviso(titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(titulo, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
        Text(valor, style = BodyMd, color = OnSurfaceVariant, textAlign = TextAlign.End)
    }
}

/** Fila con interruptor; toda la fila lo cambia. */
@Composable
private fun FilaInterruptorAvisos(icono: ImageVector?, titulo: String, detalle: String?, activo: Boolean, habilitado: Boolean, onCambio: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(activo, enabled = habilitado, role = Role.Switch, onValueChange = onCambio)
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icono?.let { Icon(it, null, tint = if (habilitado) AcentoInterfaz else OnSurfaceVariant, modifier = Modifier.size(24.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyMd, color = if (habilitado) OnSurface else OnSurfaceVariant)
            detalle?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        }
        Switch(checked = activo, onCheckedChange = null, enabled = habilitado)
    }
}

private fun horaTexto(minutos: Int): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.forLanguageTag(L.codigo)).format(LocalTime.of(minutos / 60, minutos % 60))

private fun textoCantidad(cantidad: Int): String =
    if (cantidad == 1) L.t("Hasta 1 aviso al día", "Up to 1 notification a day") else L.f("Hasta {0} avisos al día", "Up to {0} notifications a day", cantidad.toString())

/** Días abreviados, de lunes a domingo (DiasNotificaciones.resumen de iOS). */
private fun resumenDias(dias: Set<Int>): String {
    val formato = DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag(L.codigo))
    return listOf(2, 3, 4, 5, 6, 7, 1).filter { it in dias }
        .joinToString(", ") { d -> formato.format(LocalDate.now().with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.of(if (d == 1) 7 else d - 1)))) }
}

private fun resumenSilencios(config: ConfiguracionNotificaciones): String {
    if (NotificacionesService.datosInvalidos) return L.t("Revisa tus ajustes", "Check your settings")
    val partes = mutableListOf<String>()
    if (config.diasSilencio.isNotEmpty()) partes += resumenDias(config.diasSilencio)
    if (config.silencioHorario) partes += if (config.inicioSilencio == config.finSilencio) L.t("Silencio todo el día.", "Muted all day.")
        else horaTexto(config.inicioSilencio) + " – " + horaTexto(config.finSilencio)
    return if (partes.isEmpty()) L.t("Sin silencios", "No quiet settings") else partes.joinToString(" · ")
}

private fun resumenPush(): String = when {
    !PushRutasService.disponible -> L.t("No disponible en esta versión", "Unavailable in this version")
    !PushRutasService.activadas -> L.t("Desactivados", "Off")
    PushRutasService.registroConfirmado -> L.t("Registro remoto confirmado", "Remote registration confirmed")
    else -> L.t("Pendiente de sincronizar", "Waiting to sync")
}
