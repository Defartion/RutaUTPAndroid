package com.example.rutautpnative.ui.screens.mapa

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.BuildConfig
import com.example.rutautpnative.data.TemaStore
import com.example.rutautpnative.data.notificaciones.NotificacionesService
import com.example.rutautpnative.data.notificaciones.resumen
import com.example.rutautpnative.data.tracking.MapVehiclePreferences
import com.example.rutautpnative.data.tracking.PassiveTrackingCoordinator
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

//----Ajustes (AjustesSheet de iOS)----
// Apariencia, Personalización (empresa y sede) y Servicios: notificaciones,
// contribución de ubicaciones, segundo plano y micros en el mapa. Cada
// contribución pide su consentimiento antes de activarse.

@Composable
internal fun AjustesSheet(onDismiss: () -> Unit) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = TemaStore.oscuroActual
    val canalConfigurado by PassiveTrackingCoordinator.publicadorConfigurado.collectAsState()
    val contribuyendo by PassiveTrackingCoordinator.consentimiento.collectAsState()
    val segundoPlano by PassiveTrackingCoordinator.segundoPlanoPermitido.collectAsState()
    var mostrarConsentimiento by remember { mutableStateOf(false) }
    var mostrarConsentimientoSegundoPlano by remember { mutableStateOf(false) }
    var mostrarDetalles by remember { mutableStateOf(false) }
    var mostrarNotificaciones by remember { mutableStateOf(false) }
    var mostrarTematicas by remember { mutableStateOf(false) }
    var menuMicros by remember { mutableStateOf(false) }

    // El resumen de notificaciones cambia con la hora (pausas y silencios).
    val ahora by produceState(System.currentTimeMillis()) { while (true) { delay(60_000); value = System.currentTimeMillis() } }
    val resumenNotificaciones = remember(ahora, NotificacionesService.configuracion, NotificacionesService.programadas, mostrarNotificaciones) {
        NotificacionesService.resumen(contexto, java.time.Instant.ofEpochMilli(ahora))
    }
    val resumenContribucion = when {
        !canalConfigurado -> L.t("Envío de ubicaciones no configurado", "Location uploads not configured")
        contribuyendo && segundoPlano -> L.t("También en segundo plano durante viajes", "Also in the background during trips")
        else -> L.t("Solo con la app abierta", "Only while the app is open")
    }

    // La baliza necesita la ubicación; la actividad física degrada a «unknown» si se niega.
    val lanzadorPermisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permisos ->
        val ubicacion = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true || permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        PassiveTrackingCoordinator.setContribucionActivada(ubicacion)
    }
    // El servicio de segundo plano muestra una notificación: sin permiso no puede seguir.
    val permisoNotificaciones = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        PassiveTrackingCoordinator.establecerSegundoPlano(concedido)
    }

    HojaMenu(L.t("Ajustes", "Settings"), onDismiss, altoCompleto = true) {
        // Apariencia
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("APARIENCIA", "APPEARANCE"), style = LabelCapsMd, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BotonTema(Icons.Filled.LightMode, L.t("Claro", "Light"), !isDark, Modifier.weight(1f)) { scope.launch { TemaStore.establecerOscuro(false) } }
                BotonTema(Icons.Filled.DarkMode, L.t("Oscuro", "Dark"), isDark, Modifier.weight(1f)) { scope.launch { TemaStore.establecerOscuro(true) } }
            }
        }

        SeccionMenu(cabecera = L.t("Personalización", "Personalization")) {
            SelectorEmpresa(onAbrir = { mostrarTematicas = true })
        }

        SeccionMenu(cabecera = L.t("Servicios", "Services")) {
            FilaPreferencia(Icons.Filled.Notifications, L.t("Notificaciones", "Notifications"), detalle = resumenNotificaciones) {
                mostrarNotificaciones = true
            }
            DivisorSeccion(52)
            FilaInterruptor(Icons.Filled.LocationOn, L.t("Ayudar con ubicaciones", "Help with locations"), resumenContribucion,
                activo = contribuyendo && canalConfigurado, habilitado = canalConfigurado,
                pista = L.t("Activar solicita permiso para enviar ubicación y datos del viaje al servicio configurado, asociados a la cuenta de esta instalación y a un identificador de viaje. Desactivar detiene futuros envíos, sin borrar lo recibido.",
                    "Turning this on requests permission to send location and trip data to the configured service, linked to this installation's account and a trip identifier. Turning it off stops future uploads without deleting data already received.")) { activar ->
                if (activar) mostrarConsentimiento = true else PassiveTrackingCoordinator.setContribucionActivada(false)
            }
            // Depende de la contribución: sin ella no hay viajes que continuar.
            if (canalConfigurado && contribuyendo) {
                DivisorSeccion(52)
                FilaInterruptor(Icons.Filled.ShareLocation, L.t("Seguir en segundo plano", "Continue in background"),
                    L.t("Solo durante tus viajes", "Only during your trips"), activo = segundoPlano, habilitado = true,
                    pista = L.t("Permite que la contribución siga con la pantalla bloqueada o en otra app durante un viaje.",
                        "Lets contribution continue with the screen locked or in another app during a trip.")) { permitir ->
                    if (permitir) mostrarConsentimientoSegundoPlano = true else PassiveTrackingCoordinator.establecerSegundoPlano(false)
                }
            }
            DivisorSeccion(52)
            Box {
                FilaPreferencia(Icons.Filled.DirectionsBus, L.t("Micros en el mapa", "Buses on the map"),
                    detalle = MapVehiclePreferences.titulo(MapVehiclePreferences.limite)) { menuMicros = true }
                DropdownMenu(expanded = menuMicros, onDismissRequest = { menuMicros = false }) {
                    MapVehiclePreferences.opciones.forEach { limite ->
                        DropdownMenuItem(text = { Text(MapVehiclePreferences.titulo(limite)) },
                            trailingIcon = { if (MapVehiclePreferences.limite == limite) Icon(Icons.Filled.Check, null) },
                            onClick = { MapVehiclePreferences.establecer(limite); menuMicros = false })
                    }
                }
            }
            DivisorSeccion(52)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { mostrarDetalles = true }
                .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Info, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                Text(L.t("Uso de ubicaciones", "Location data use"), style = BodySm, color = AcentoInterfaz)
            }
        }

        // Solo en compilaciones de prueba: recorre una línea real con GPS
        // sintético y publica observaciones reales. iOS lo tiene como opción de
        // depuración, fuera de la app publicada.
        if (BuildConfig.DEBUG && canalConfigurado) {
            val demoActivo by PassiveTrackingCoordinator.demoActivo.collectAsState()
            SeccionMenu(cabecera = L.t("Prueba", "Test"),
                pie = L.t("Recorre una línea real con GPS sintético: la app detecta el abordaje, publica observaciones reales y — con el agregador o el backend corriendo — el bus aparece en vivo en el mapa. Termina solo con el descenso simulado (~2 min).",
                    "Rides a real line with synthetic GPS: the app detects boarding, publishes real observations and — with the aggregator or backend running — the bus shows up live on the map. Ends on its own with the simulated alighting (~2 min).")) {
                FilaPreferencia(if (demoActivo) Icons.Filled.StopCircle else Icons.Filled.PlayCircle,
                    if (demoActivo) L.t("Detener viaje de prueba", "Stop test ride") else L.t("Simular un viaje de prueba", "Simulate a test ride"),
                    flecha = false, onClick = if (contribuyendo) ({
                        if (demoActivo) PassiveTrackingCoordinator.detenerViajeDemo() else PassiveTrackingCoordinator.iniciarViajeDemo()
                    }) else null)
            }
        }
    }

    if (mostrarNotificaciones) com.example.rutautpnative.ui.screens.NotificacionesScreen(onCerrar = { mostrarNotificaciones = false })
    if (mostrarTematicas) SelectorTematicasSheet(onCerrar = { mostrarTematicas = false })

    // El alcance se declara ANTES de pedir el consentimiento: por defecto la
    // baliza solo transmite con la app abierta.
    if (mostrarConsentimiento) AlertDialog(
        onDismissRequest = { mostrarConsentimiento = false },
        title = { Text(L.t("Ayudar con ubicaciones en tiempo real", "Help with real-time locations")) },
        text = { Text(L.t("Solo tras confirmar un viaje se enviarán ubicación, fecha, ruta y datos de movimiento al servicio configurado, asociados a la cuenta de esta instalación y al identificador del viaje. La cuenta permite relacionar distintos viajes. El servidor puede conservar un historial sin borrado automático, según su configuración. Por defecto, el envío se pausa en segundo plano o con la pantalla bloqueada; puedes permitir que continúe durante tus viajes. Desactivar detiene futuros envíos; no borra lo recibido.",
            "Only after confirming a trip will location, time, route and motion data be sent to the configured service, linked to this installation's account and the trip identifier. The account allows different trips to be linked. Depending on its configuration, the server may keep a history without automatic deletion. By default, uploads pause in the background or while the screen is locked; you can allow them to continue during your trips. Turning this off stops future uploads; it does not delete data already received."), style = BodySm) },
        confirmButton = {
            TextButton(onClick = {
                mostrarConsentimiento = false
                lanzadorPermisos.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACTIVITY_RECOGNITION))
            }) { Text(L.t("Aceptar y activar", "Accept and turn on")) }
        },
        dismissButton = { TextButton(onClick = { mostrarConsentimiento = false }) { Text(L.t("Cancelar", "Cancel")) } }
    )

    if (mostrarConsentimientoSegundoPlano) AlertDialog(
        onDismissRequest = { mostrarConsentimientoSegundoPlano = false },
        title = { Text(L.t("¿Seguir ayudando en segundo plano?", "Keep helping in the background?")) },
        text = { Text(L.t("Durante un viaje, RutaUTP seguirá usando tu ubicación y enviando los mismos datos aunque bloquees la pantalla o cambies de app. Android mostrará una notificación mientras siga activo. Se detiene al terminar el viaje y consume más batería. Puedes desactivarlo cuando quieras.",
            "During a trip, RutaUTP will keep using your location and sending the same data even if you lock the screen or switch apps. Android shows a notification while active. It stops at the end of the trip and uses more battery. You can turn it off at any time."), style = BodySm) },
        confirmButton = {
            TextButton(onClick = {
                mostrarConsentimientoSegundoPlano = false
                if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(contexto,
                        Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else PassiveTrackingCoordinator.establecerSegundoPlano(
                    androidx.core.app.NotificationManagerCompat.from(contexto).areNotificationsEnabled())
            }) { Text(L.t("Permitir en segundo plano", "Allow in background")) }
        },
        dismissButton = { TextButton(onClick = { mostrarConsentimientoSegundoPlano = false }) { Text(L.t("Cancelar", "Cancel")) } }
    )

    if (mostrarDetalles) AlertDialog(
        onDismissRequest = { mostrarDetalles = false },
        title = { Text(L.t("Contribución de ubicaciones", "Location contribution")) },
        text = {
            Text(L.t("Si lo activas, la app analizará tu ubicación y actividad física para detectar viajes. Tras confirmar uno, enviará al servicio configurado ubicación y precisión, fecha, ruta y línea, velocidad, rumbo y actividad física, junto a la cuenta de esta instalación y un identificador de viaje. La cuenta permite relacionar distintos viajes. El servidor puede conservar un historial sin borrado automático, según su configuración. Por defecto, la contribución se pausa en segundo plano o con la pantalla bloqueada; si lo permites, continúa solo durante tus viajes. Desactivarla detiene futuros envíos, sin borrar lo ya recibido.",
                "If you turn this on, the app will analyse your location and motion activity to detect trips. After confirming one, it will send location and accuracy, time, route and line, speed, heading and motion activity to the configured service, along with this installation's account and a trip identifier. The account allows different trips to be linked. Depending on its configuration, the server may keep a history without automatic deletion. By default, contribution pauses in the background or while the screen is locked; if you allow it, it continues only during your trips. Turning it off stops future uploads without deleting data already received.") +
                (if (canalConfigurado) "" else "\n\n" + L.t("Puedes ver los micros, pero el envío de ubicaciones desde este teléfono aún no está configurado. Necesita una cuenta propia para enviar sus aportes.",
                    "You can see buses, but location uploads from this phone are not configured yet. It needs its own account to send contributions.")),
                style = BodySm)
        },
        confirmButton = { TextButton(onClick = { mostrarDetalles = false }) { Text(L.t("Entendido", "OK")) } }
    )
}

@Composable
private fun BotonTema(icono: ImageVector, etiqueta: String, elegido: Boolean, modifier: Modifier, alElegir: () -> Unit) {
    Column(
        modifier.heightIn(min = 88.dp).clip(RoundedCornerShape(12.dp))
            .background(if (elegido) PrimaryContainer else SurfaceContainerLow)
            .selectable(elegido, role = Role.RadioButton, onClick = alElegir)
            .clearAndSetSemantics {
                contentDescription = L.t("Apariencia ", "Appearance ") + etiqueta
                selected = elegido
                role = Role.RadioButton
                onClick { alElegir(); true }
            }
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Icon(icono, null, tint = if (elegido) OnPrimaryContainer else OnSurface, modifier = Modifier.size(28.dp))
        Text(etiqueta, style = BodyMdMedium, color = if (elegido) OnPrimaryContainer else OnSurface)
    }
}

/** Fila con interruptor: toda la fila lo cambia, como un Toggle de iOS. */
@Composable
private fun FilaInterruptor(icono: ImageVector, titulo: String, detalle: String, activo: Boolean, habilitado: Boolean,
    pista: String, onCambio: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(activo, enabled = habilitado, role = Role.Switch, onValueChange = onCambio)
            .semantics { stateDescription = detalle; contentDescription = titulo + ". " + pista }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icono, null, tint = if (habilitado) AcentoInterfaz else OnSurfaceVariant, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyMd, color = if (habilitado) OnSurface else OnSurfaceVariant)
            Text(detalle, style = BodySm, color = OnSurfaceVariant)
        }
        Switch(checked = activo, onCheckedChange = null, enabled = habilitado)
    }
}
