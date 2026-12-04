package com.example.rutautpnative.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import com.example.rutautpnative.ui.components.AppHaptics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.rutautpnative.data.*
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.tracking.*
import com.example.rutautpnative.navigation.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun SaludoSeguridad(fecha: Date? = null, zonaHoraria: TimeZone = TimeZone.getDefault()) {
    val contexto = LocalContext.current
    val ahora by produceState(fecha ?: Date(), fecha) { if (fecha == null) while (true) { delay(30_000); value = Date() } }
    val hora = Calendar.getInstance(zonaHoraria).apply { time = ahora }.get(Calendar.HOUR_OF_DAY)
    val saludo = when (hora) { in 5..11 -> L.t("Buenos días", "Good morning"); in 12..18 -> L.t("Buenas tardes", "Good afternoon"); else -> L.t("Buenas noches", "Good evening") }
    val idioma = Locale.forLanguageTag(L.codigo)
    // Plantilla «EEEE d MMMM» de iOS en el orden del idioma, con mayúscula en cada palabra.
    val textoFecha = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(idioma, "EEEEdMMMM"), idioma)
        .apply { timeZone = zonaHoraria }.format(ahora)
        .split(" ").joinToString(" ") { palabra -> palabra.replaceFirstChar { it.titlecase(idioma) } }
    // La hora sigue el formato de 12 o 24 horas del teléfono (plantilla «jmm» de iOS).
    val textoHora = android.text.format.DateFormat.getTimeFormat(contexto)
        .apply { timeZone = zonaHoraria }.format(ahora)
    val saludoYFecha: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(saludo, style = HeadlineBody, color = OnSurface)
            Text(textoFecha, style = BodySm, color = OnSurfaceVariant)
        }
    }
    val reloj: @Composable () -> Unit = { Text(textoHora, style = HeadlineSm, color = AcentoInterfaz, maxLines = 1, softWrap = false) }
    // Si la hora no cabe junto al saludo, baja bajo la fecha (ViewThatFits de iOS).
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
        if (LocalDensity.current.fontScale >= 1.5f || maxWidth < 260.dp) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { saludoYFecha(); reloj() }
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.weight(1f)) { saludoYFecha() }
            reloj()
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun AyudaRapidaSeguridad(onEmergencia: () -> Unit, onEditarContacto: () -> Unit, onReportar: () -> Unit) {
    val context = LocalContext.current
    val store = PreferenciasPerfilStore
    var llamar by remember { mutableStateOf(false) }
    val principal = ContactoEmergencia.telefonoValido(store.emergenciaNumero)
    val alternativo = ContactoEmergencia.telefonoValido(store.emergenciaAlternativo)?.takeIf { it != principal }
    val textoGrande = LocalDensity.current.fontScale >= 1.5f
    val nombre = store.emergenciaNombre.trim()
    val iniciales = nombre.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).map { it.first() }.joinToString("").uppercase()
    val relacion = Parentesco.desdeClave(store.emergenciaParentesco) ?: store.emergenciaParentesco
    val detalle = if (principal != null && nombre.isNotEmpty()) listOf(nombre, relacion).filter { it.isNotEmpty() }.joinToString(" · ")
        else L.t("Mi contacto", "My contact")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Emergencias: botón ancho con el teléfono y el texto alineados a la izquierda.
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp)).background(PrimaryFill)
            .clickable(role = Role.Button) { com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia("seguridad.emergencia", onEmergencia) }
            .clearAndSetSemantics { contentDescription = L.t("Llamar al 105 emergencias", "Call emergency services at 105"); role = Role.Button }
            .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Phone, null, tint = OnPrimaryFill, modifier = Modifier.size(20.dp))
            Text(L.t("Emergencias", "Emergency"), style = BodyMdMedium, color = OnPrimaryFill)
        }
        val contacto: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier) {
                Column(Modifier.fillMaxWidth().heightIn(min = 114.dp).clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada)
                    .combinedClickable(
                        onClickLabel = if (principal == null) L.t("Configura tu contacto de emergencia", "Set up your emergency contact") else nombre.ifEmpty { null },
                        onLongClickLabel = L.t("Editar contacto", "Edit contact"),
                        onLongClick = { AppHaptics.impacto(); onEditarContacto() }) {
                        AppHaptics.seleccion()
                        if (principal == null) onEditarContacto() else llamar = true
                    }
                    .semantics(mergeDescendants = true) {
                        contentDescription = if (principal == null) L.t("Añadir contacto", "Add contact") else L.t("Llamar a mi contacto", "Call my contact")
                        role = Role.Button
                    }
                    .padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(SurfaceContainerHigh), contentAlignment = Alignment.Center) {
                            if (principal != null && iniciales.isNotEmpty()) Text(iniciales, style = BodySmMedium, color = AcentoInterfaz, maxLines = 1)
                            else Icon(Icons.Filled.Person, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        if (principal == null) Icon(Icons.Filled.Add, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (principal == null) L.t("Añadir contacto", "Add contact") else L.t("Llamar", "Call"), style = BodyMdMedium, color = OnSurface)
                        Text(detalle, style = BodyXs, color = OnSurface)
                    }
                }
                // Lápiz aparte, solo con un contacto guardado.
                if (principal != null) IconButton(onClick = onEditarContacto, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(44.dp)) {
                    Icon(Icons.Filled.Edit, L.t("Editar contacto de emergencia", "Edit emergency contact"), tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                }
            }
        }
        val reportar: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.heightIn(min = 114.dp).clip(RoundedCornerShape(18.dp)).background(SurfaceContainerLowest)
                .clickable(role = Role.Button) { com.example.rutautpnative.data.senias.SeniasOverlay.ejecutarTrasVerSenia("seguridad.reportar", onReportar) }
                .padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(Icons.Filled.WarningAmber, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                Text(L.t("Reportar", "Report"), style = BodyMdMedium, color = OnSurface)
            }
        }
        if (textoGrande) { contacto(Modifier.fillMaxWidth()); reportar(Modifier.fillMaxWidth()) }
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            contacto(Modifier.weight(1f)); reportar(Modifier.weight(1f))
        }
    }
    if (llamar) AlertDialog(onDismissRequest = { llamar = false }, title = { Text(L.t("Llamar a mi contacto", "Call my contact")) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(listOfNotNull(nombre.ifEmpty { null }, principal, alternativo?.let { L.t("Teléfono alternativo", "Alternate phone") + ": " + it }).joinToString("\n"))
            alternativo?.let { numero -> TextButton(onClick = { llamar = false; marcarTelefono(context, numero) }) { Text(L.t("Llamar al otro número", "Call the alternate number")) } }
            // Contactos 2 y 3; el principal sigue arriba (beacb63 de iOS).
            ContactosEmergenciaStore.llamables.filter { it.ranura > 0 }.forEach { otro ->
                TextButton(onClick = { llamar = false; otro.numero?.let { marcarTelefono(context, it) } }) { Text(L.t("Llamar a ", "Call ") + otro.nombreVisible) }
            } } },
        confirmButton = { TextButton(onClick = { llamar = false; principal?.let { marcarTelefono(context, it) } }) { Text(L.t("Llamar", "Call")) } },
        dismissButton = { TextButton(onClick = { llamar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

@Composable
internal fun AvisosLineasSeguridad(router: AppRouter, rutas: List<RutaGTFS>) {
    val contexto = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val referencias by LineasGuardadasStore.observar().collectAsState(initial = emptyList())
    val invalidas by LineasGuardadasStore.datosInvalidos.collectAsState()
    val activa by PassiveTrackingCoordinator.rutaViajeSeleccionada.collectAsState()
    val iniciada by PassiveTrackingCoordinator.viajeIniciadoEn.collectAsState()
    val ids = (if (invalidas) emptySet() else referencias.map { it.routeId }.toSet()) + if (iniciada != null) setOfNotNull(activa?.routeId) else emptySet()
    val servicio by com.example.rutautpnative.data.tracking.RouteChangesStore.servicio.collectAsState()
    val listo by (servicio?.listo ?: remember { MutableStateFlow(false) }).collectAsState()
    val alertas by com.example.rutautpnative.data.tracking.RouteChangesStore.alertas.collectAsState()
    val vigentes = alertas.filter { it.routeId in ids }.sortedWith(compareBy<RouteChangesService.AlertaCambio> { it.routeId != activa?.routeId }.thenBy { it.expiresAt })
    var abrir by remember { mutableStateOf(false) }
    var rutaInicial by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(L.t("Avisos de tus líneas", "Your line alerts"), style = HeadlineSm, color = OnSurface)
        Text(L.t("Tus guardadas y tu viaje activo", "Your saved lines and active trip"), style = BodySm, color = OnSurfaceVariant)
        Surface(shape = RoundedCornerShape(20.dp), color = SuperficieAgrupada) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    invalidas -> Text(L.t("No pudimos leer tus líneas guardadas. Los datos originales se conservan.", "Couldn't read your saved lines. Original data is preserved."), color = AppError)
                    ids.isEmpty() -> { Text(L.t("Empieza con tus líneas", "Start with your lines"), style = BodyMdMedium); Text(L.t("Guarda una línea para ver sus obras, cierres y desvíos aquí.", "Save a line to see its roadworks, closures and detours here."), style = BodySm, color = OnSurfaceVariant); TextButton(onClick = { router.navigate(AppScreen.Guardado) }) { Text(L.t("Elegir líneas", "Choose lines")) } }
                    !listo -> { Text(L.t("Sin información actualizada", "No up-to-date information"), style = BodyMdMedium); Text(L.t("No podemos consultar los avisos ahora. Se actualizarán al conectar.", "We can't check alerts now. They'll update when connected."), style = BodySm, color = OnSurfaceVariant); TextButton(onClick = { servicio?.stop(); servicio?.start() }) { Text(L.t("Actualizar", "Refresh")) } }
                    vigentes.isEmpty() -> { Text(L.t("Sin avisos vigentes", "No current alerts"), style = BodyMdMedium); Text(L.t("No hay avisos confirmados para tus líneas ahora.", "No confirmed alerts for your lines right now."), style = BodySm, color = OnSurfaceVariant) }
                    else -> vigentes.forEach { aviso -> TextButton(onClick = { rutaInicial = aviso.routeId; abrir = true }, modifier = Modifier.fillMaxWidth()) { Text((rutas.firstOrNull { it.id == aviso.routeId }?.lineaConLetra ?: aviso.routeId) + " · " + aviso.place, modifier = Modifier.weight(1f)); Icon(Icons.Filled.ChevronRight, null) } }
                }
            }
        }
    }
    if (abrir) RouteChangesSheet(onDismiss = { abrir = false }, rutaInicial = rutaInicial)
}
