package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.model.afiliacionPerfil

import android.graphics.Bitmap
import android.view.accessibility.AccessibilityManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import com.example.rutautpnative.data.notificaciones.resumen
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.*
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.data.imagenes.*
import com.example.rutautpnative.data.negocios.*
import com.example.rutautpnative.data.notificaciones.NotificacionesService
import com.example.rutautpnative.data.senias.*
import com.example.rutautpnative.model.Negocio
import com.example.rutautpnative.navigation.*
import com.example.rutautpnative.ui.components.BottomNavBar
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilScreen(router: AppRouter) {
    val contexto = LocalContext.current
    val empresa = TematicaEmpresaStore.seleccion
    val scope = rememberCoroutineScope()
    val nombre = com.example.rutautpnative.model.CuentaPerfil.muestra.nombre
    val modoSenias by remember { SeniasPrefs.observarActivo() }.collectAsState(initial = false)
    val foto by produceState<Bitmap?>(null, ProfileImageStore.revision) { value = withContext(Dispatchers.IO) { ProfileImageStore.cargar(contexto) } }
    val carnetGuardado by produceState(false, CarnetImageStore.revision, empresa.id) { value = withContext(Dispatchers.IO) { CarnetImageStore.existe(contexto, empresa.id) } }
    val cupones by produceState<List<Negocio>>(emptyList()) {
        CuponesStore.observarIds().collect { ids -> value = NegociosService.todos().filter { it.cupon != null && it.id in ids }.sortedBy { it.nombre } }
    }
    var conexionTransporte by remember { mutableStateOf(false) }
    var idiomas by remember { mutableStateOf(false) }
    var notificaciones by remember { mutableStateOf(false) }
    var datos by remember { mutableStateOf(false) }
    var credenciales by remember { mutableStateOf(false) }
    var respaldos by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    val red by ConectividadService.estado.collectAsState()
    val offlineManual by ConectividadService.manual.collectAsState()
    var accesibilidad by remember { mutableStateOf(false) }
    var recargar by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf(false) }
    var tarjetas by remember { mutableStateOf(false) }
    var fotoCarnet by remember { mutableStateOf(false) }
    var digital by remember { mutableStateOf(false) }
    var detalleNegocio by remember { mutableStateOf<Negocio?>(null) }
    var ubicacionInfo by remember { mutableStateOf(false) }
    var ampliarUbicacion by remember { mutableStateOf(false) }
    val talkback = (contexto.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true
    val rol = empresa.afiliacionPerfil

    // Resumen de notificaciones como en Ajustes; se actualiza cada minuto.
    val ahora by produceState(System.currentTimeMillis()) { while (true) { kotlinx.coroutines.delay(60_000); value = System.currentTimeMillis() } }
    val mostrarFoto = PreferenciasVisualesPerfilStore.visible(CarnetPerfil.FOTO, empresa)
    val mostrarDigital = PreferenciasVisualesPerfilStore.visible(CarnetPerfil.DIGITAL, empresa)

    Scaffold(containerColor = AppBackground, contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = { BottomNavBar(router) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).statusBarsPadding(),
            contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)) {
            item(key = "identidad") {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    PerfilIdentidad(nombre, rol, foto, carnetGuardado && mostrarFoto) { datos = true }
                }
            }
            item(key = "billetera") {
                // Mi billetera
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(L.t("Mi billetera", "My wallet"), style = HeadlineSm, color = OnSurface,
                            modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() })
                        Row(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClickLabel = L.t("Elige qué carnés aparecen en tu billetera", "Choose which cards appear in your wallet")) {
                                com.example.rutautpnative.ui.components.AppHaptics.impacto(); credenciales = true
                            }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Tune, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                            Text(L.t("Credenciales", "Credentials"), style = BodySmMedium, color = AcentoInterfaz)
                        }
                    }
                    MonederoCard({ recargar = true }, { qr = true }, empresa)
                    GrupoPerfil {
                        if (mostrarFoto) {
                            FilaPerfil(Icons.Filled.Badge, tituloBreve(CarnetPerfil.FOTO, empresa), if (carnetGuardado) L.t("Ver foto", "View photo") else L.t("Añadir foto", "Add photo")) { fotoCarnet = true }
                            SeparadorPerfil()
                        }
                        if (mostrarDigital) {
                            FilaPerfil(Icons.Filled.AccountBox, tituloBreve(CarnetPerfil.DIGITAL, empresa), L.t("Muestra · sin validez", "Sample · not valid")) { digital = true }
                            SeparadorPerfil()
                        }
                        FilaPerfil(Icons.Filled.CreditCard, L.t("Mis tarjetas", "My cards"), L.t("Referencias locales · sin pagos", "Local references · no payments"),
                            pista = L.t("Organiza referencias guardadas en este dispositivo. No permite pagar", "Organize references saved on this device. Payments are not supported")) { tarjetas = true }
                    }
                }
            }
            item(key = "cupones") {
                MisCuponesSection(cupones, { router.navigate(AppScreen.TrackingDemo) }, { negocio -> scope.launch { CuponesStore.alternarCupon(negocio) } }, { detalleNegocio = it },
                    modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (TransporteApp.busesUTPDisponibles) {
                item(key = "utp") { Box(Modifier.padding(horizontal = 20.dp)) { ModoBusesUTPSection() } }
            }
            item(key = "preferencias") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    SeccionPerfil(L.t("Preferencias", "Preferences")) {
                        FilaPerfil(Icons.Filled.Language, L.t("Idioma", "Language"), L.nombreIdioma) { idiomas = true }
                        SeparadorPerfil()
                        FilaPerfil(Icons.Filled.Notifications, L.t("Notificaciones", "Notifications"),
                            NotificacionesService.resumen(contexto, java.time.Instant.ofEpochMilli(ahora))) { notificaciones = true }
                        SeparadorPerfil()
                        FilaPerfil(Icons.Filled.CloudSync, L.t("Conexión de transporte", "Transport connection"),
                            com.example.rutautpnative.data.conexion.ConexionInstalacionStore.revision.let {
                                if (com.example.rutautpnative.data.conexion.ConexionInstalacionStore.receptor() == null) L.t("Sin cuenta en este teléfono", "No account on this phone") else L.t("Cuenta guardada", "Account saved")
                            }) { conexionTransporte = true }
                        SeparadorPerfil()
                        FilaPerfil(Icons.Filled.WifiOff, L.t("Modo offline", "Offline mode"), when {
                            offlineManual -> L.t("Activado", "On")
                            red == ConectividadService.Estado.SIN_CONEXION -> L.t("Sin conexión · automático", "No connection · automatic")
                            else -> L.t("Automático", "Automatic")
                        }, colorIcono = Secondary,
                            pista = L.t("Muestra la conexión, activa el modo y qué funciona sin internet", "Shows the connection, turns the mode on and what works without internet")) { offline = true }
                    }
                }
            }
            item(key = "accesibilidad") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    SeccionPerfil(L.t("Accesibilidad", "Accessibility")) {
                        SwitchPerfil(Icons.Filled.SignLanguage, L.t("Modo Señas", "Sign Language Mode"), modoSenias, colorIcono = Tertiary) { activo ->
                            scope.launch { SeniasPrefs.establecerActivo(activo); if (activo) SeniasOverlay.mostrarActivacionDelModo() else SeniasOverlay.cancelarPorNavegacion() }
                        }
                        SeparadorPerfil()
                        FilaPerfil(if (talkback) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, "TalkBack",
                            if (talkback) L.t("Activado", "On") else L.t("Desactivado", "Off"),
                            pista = L.t("Muestra instrucciones de activación y gestos de navegación", "Shows activation instructions and navigation gestures")) { accesibilidad = true }
                    }
                }
            }
            item(key = "privacidad") {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SeccionPerfil(L.t("Privacidad y datos", "Privacy and data")) {
                            FilaPerfil(Icons.Filled.AccountCircle, L.t("Datos personales", "Personal details")) { datos = true }
                            SeparadorPerfil()
                            FilaPerfil(Icons.Filled.Archive, L.t("Respaldos guardados", "Saved backups")) { respaldos = true }
                            SeparadorPerfil()
                            SwitchPerfil(Icons.Filled.LocationOn, L.t("Preferencia de ubicación", "Location preference"), PreferenciasPerfilStore.compartirUbicacion, colorIcono = Secondary) {
                                PreferenciasPerfilStore.establecerCompartirUbicacion(it); ubicacionInfo = true
                            }
                        }
                        MasInformacion(L.t("Sobre la ubicación", "About location"), ampliarUbicacion, { ampliarUbicacion = it }) {
                            Text(L.t("La preferencia de compartir ubicación se guarda en este dispositivo. No comparte tu ubicación con otros usuarios ni desactiva el GPS del mapa.",
                                "The location sharing preference is saved on this device. It does not share your location with other users or turn off map GPS."),
                                style = BodySm, color = OnSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (conexionTransporte) ConexionTransporteScreen { conexionTransporte = false }
    if (idiomas) com.example.rutautpnative.ui.components.SelectorIdiomaSheet { idiomas = false }
    if (credenciales) CredencialesSheet(empresa) { credenciales = false }
    if (notificaciones) NotificacionesScreen { notificaciones = false }
    if (datos) DatosPersonalesSheet { datos = false }
    if (respaldos) RespaldosRecuperacionSheet { respaldos = false }
    if (offline) OfflineMapSheet { offline = false }
    if (accesibilidad) AyudaAccesibilidadSheet { accesibilidad = false }
    if (recargar) RecargarSaldoSheet { recargar = false }
    // Pagar con QR abre directo el lector, como en las apps de billetera (iOS).
    if (qr) EscanerQRScreen { qr = false }
    if (tarjetas) MetodosPagoSheet { tarjetas = false }
    if (digital) CarneDigitalScreen(nombre, empresa) { digital = false }
    if (fotoCarnet) VisorFotoCarnet(empresa) { fotoCarnet = false }
    detalleNegocio?.let { NegocioDetalleSheet(it, onCerrar = { detalleNegocio = null }) }
    if (ubicacionInfo) {
        val activa = PreferenciasPerfilStore.compartirUbicacion
        AlertDialog(onDismissRequest = { ubicacionInfo = false },
            title = { Text(if (activa) L.t("Preferencia activada", "Preference enabled") else L.t("Preferencia desactivada", "Preference disabled")) },
            text = { Text(if (activa) L.t("Se guardó tu preferencia. Esta versión no comparte tu ubicación con otros usuarios ni modifica los permisos de GPS de Android.",
                    "Your preference was saved. This version does not share your location with other users or change Android GPS permissions.")
                else L.t("Se guardó tu preferencia. El GPS del mapa se controla por separado; este ajuste no cambia los permisos de Android.",
                    "Your preference was saved. Map GPS is controlled separately; this setting does not change Android permissions.")) },
            confirmButton = { TextButton(onClick = { ubicacionInfo = false }) { Text(L.t("Entendido", "Got it")) } })
    }
}

/** Nombre corto del carné en la billetera (tituloBreve de iOS). */
private fun tituloBreve(carnet: CarnetPerfil, empresa: TematicaEmpresa): String = when {
    carnet == CarnetPerfil.DIGITAL -> L.t("Carné Digital", "Digital ID")
    empresa == TematicaEmpresa.UTP -> L.t("Foto del carné", "Card photo")
    else -> L.t("Foto de credencial", "ID photo")
}

/** Con tema oscuro todos los iconos usan el acento, como en iOS. */
@Composable
private fun colorIconoPerfil(base: Color): Color = if (OnSurface.luminance() > 0.5f) AcentoInterfaz else base

@Composable
private fun GrupoPerfil(contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada), content = contenido)
}

/** Título pequeño en mayúsculas sobre el grupo, como en Ajustes de iOS. */
@Composable
private fun TituloSeccionPerfil(titulo: String) {
    Text(titulo.uppercase(java.util.Locale.forLanguageTag(L.codigo)), color = OnSurfaceVariant,
        style = BodySm.copy(fontWeight = FontWeight.SemiBold),
        modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() })
}

@Composable
private fun SeccionPerfil(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloSeccionPerfil(titulo)
        GrupoPerfil(contenido)
    }
}

@Composable
private fun SeparadorPerfil() { HorizontalDivider(Modifier.padding(start = 56.dp), color = OutlineVariant.copy(alpha = .4f)) }

@Composable
private fun FilaPerfil(icono: ImageVector, titulo: String, detalle: String? = null, colorIcono: Color = AcentoInterfaz,
    pista: String? = null, accion: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClickLabel = pista) { com.example.rutautpnative.ui.components.AppHaptics.impacto(); accion() }
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Icon(icono, null, tint = colorIconoPerfil(colorIcono), modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyMd, color = OnSurface)
            detalle?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = .55f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SwitchPerfil(icono: ImageVector, titulo: String, valor: Boolean, colorIcono: Color = AcentoInterfaz, detalle: String? = null,
    accion: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .toggleable(value = valor, role = Role.Switch) { accion(it) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Icon(icono, null, tint = colorIconoPerfil(colorIcono), modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyMd, color = OnSurface)
            detalle?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        }
        Switch(valor, onCheckedChange = null)
    }
}

/** «Más información» que se despliega, como el DisclosureGroup de iOS. */
@Composable
private fun MasInformacion(titulo: String, abierto: Boolean, onCambio: (Boolean) -> Unit, contenido: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .toggleable(value = abierto, role = Role.Button) { onCambio(it) }
            .semantics { stateDescription = if (abierto) L.t("Expandido", "Expanded") else L.t("Contraído", "Collapsed") },
            verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, style = BodySm, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
            Icon(if (abierto) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
        }
        if (abierto) Box(Modifier.padding(top = 6.dp)) { contenido() }
    }
}

/** Modo UTP (ModoBusesUTPSection de iOS): interruptor, estado y más información. */
@Composable
private fun ModoBusesUTPSection() {
    val activado = TransporteApp.busesUTPActivos
    var info by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloSeccionPerfil(L.t("Transporte", "Transport"))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .toggleable(value = activado, role = Role.Switch,
                    onValueChange = { TransporteApp.establecerBusesUTP(it) })
                .semantics(mergeDescendants = true) {
                    contentDescription = L.t("Buses de la UTP", "UTP buses") + ". " + (if (activado)
                        L.t("Vuelve al transporte urbano y termina el viaje en curso", "Returns to city transport and ends the current trip")
                        else L.t("Cambia el mapa y las rutas al transporte de la UTP y termina el viaje en curso", "Switches the map and routes to UTP transport and ends the current trip"))
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.DirectionsBus, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp)) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(L.t("Buses UTP", "UTP buses"), style = BodyMd, color = OnSurface)
                    Text(if (activado) (if (TransporteApp.rutasUTPPendientes) L.t("Rutas pendientes", "Routes pending") else L.t("Modo UTP activado", "UTP mode on"))
                        else L.t("Transporte urbano", "City transport"), style = BodySm, color = OnSurfaceVariant)
                }
                Switch(activado, onCheckedChange = null)
            }
            Text(L.t("Cambiar de modo termina tu viaje actual.", "Switching modes ends your current trip."), style = BodyXs, color = OnSurfaceVariant,
                modifier = Modifier.padding(start = 56.dp, end = 16.dp))
            MasInformacion(L.t("Más información", "More information"), info, { info = it }) {
                Text(if (TransporteApp.rutasUTPPendientes) TransporteApp.mensajePendiente
                    else L.t("Al activarlo, el mapa y las rutas usarán los buses de la UTP. Al desactivarlo, volverás al transporte urbano.",
                        "When enabled, the map and routes use UTP buses. When disabled, you return to city transport."), style = BodySm, color = OnSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** Credenciales (PerfilPreferenciasVisuales de iOS): qué carnés se ven en la billetera. */
@Composable
private fun CredencialesSheet(empresa: TematicaEmpresa, onCerrar: () -> Unit) {
    var info by remember { mutableStateOf(false) }
    com.example.rutautpnative.ui.components.HojaMenu(L.t("Credenciales", "Credentials"), onCerrar, textoCerrar = L.t("Listo", "Done")) {
        com.example.rutautpnative.ui.components.SeccionMenu(cabecera = empresa.nombre, pie = L.t("Ocultarlas conserva tus fotos.", "Hiding them keeps your photos.")) {
            CarnetPerfil.entries.forEachIndexed { i, carnet ->
                if (i > 0) com.example.rutautpnative.ui.components.DivisorSeccion(56)
                val visible = PreferenciasVisualesPerfilStore.visible(carnet, empresa)
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .toggleable(value = visible, role = Role.Switch) { PreferenciasVisualesPerfilStore.establecer(it, carnet, empresa) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (carnet == CarnetPerfil.FOTO) Icons.Filled.Badge else Icons.Filled.AccountBox, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                    Text(tituloBreve(carnet, empresa), style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                    Switch(visible, onCheckedChange = null)
                }
            }
        }
        com.example.rutautpnative.ui.components.SeccionMenu {
            Box(Modifier.padding(vertical = 4.dp)) {
                MasInformacion(L.t("Más información", "More information"), info, { info = it }) {
                    Text(L.f("Elige los carnets que aparecen en tu billetera de {0}. Se recuerda para cada empresa; ocultarlos conserva tus fotos.",
                        "Choose the cards shown in your {0} wallet. Choices are remembered for each company; hiding cards keeps your photos.", empresa.nombre),
                        style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        }
    }
}
