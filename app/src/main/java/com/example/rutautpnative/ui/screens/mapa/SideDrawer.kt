package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import com.example.rutautpnative.data.TemaStore
import com.example.rutautpnative.data.tracking.PassiveTrackingCoordinator
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import com.example.rutautpnative.model.afiliacionPerfil
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.reducirMovimiento
import com.example.rutautpnative.ui.components.senableAccion
import kotlinx.coroutines.delay

//----Menú lateral del Mapa (SideDrawer de iOS d2a5fed)----
// Panel con «Menú principal», el acceso al perfil y las opciones en grupos; cada
// opción abre su hoja. Entra deslizándose, se cierra arrastrando hacia la
// izquierda y, con «Quitar animaciones», aparece y desaparece sin movimiento.
// Para TalkBack es un diálogo: lo de detrás queda fuera del recorrido.
@Composable
fun SideDrawer(router: AppRouter, onClose: () -> Unit) {
    var activeSheet by remember { mutableStateOf<DrawerSheet?>(null) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    val reducir = reducirMovimiento()
    val densidad = LocalDensity.current
    val empresa = com.example.rutautpnative.ui.theme.TematicaEmpresaStore.seleccion
    val cuenta = com.example.rutautpnative.model.CuentaPerfil.muestra

    // 0 = fuera de la pantalla, 1 = abierto. Al cerrar se espera la salida.
    var abierto by remember { mutableStateOf(false) }
    var cerrando by remember { mutableStateOf(false) }
    var arrastre by remember { mutableFloatStateOf(0f) }
    val progreso by animateFloatAsState(if (abierto && !cerrando) 1f else 0f,
        tween(if (reducir) 0 else 280, easing = FastOutSlowInEasing), label = "menu")
    LaunchedEffect(Unit) { abierto = true }
    LaunchedEffect(cerrando) {
        if (!cerrando) return@LaunchedEffect
        if (!reducir) delay(280)
        onClose()
    }
    fun cerrar() { cerrando = true }

    val tituloMenu = L.t("Menú principal", "Main menu")
    Dialog(onDismissRequest = ::cerrar, properties = DialogProperties(usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val ancho = minOf(340.dp, (maxWidth - 32.dp).coerceAtLeast(0.dp))
            val anchoPx = with(densidad) { (ancho + 20.dp).toPx() }
            // Fondo: se oscurece con el avance del panel; tocarlo cierra.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progreso }
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(interactionSource = null, indication = null) { cerrar() }
                    .semantics { invisibleToUser() }
            )

            Column(
                modifier = Modifier
                    .width(ancho)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = -(1f - progreso) * anchoPx + arrastre }
                    .background(AppBackground)
                    .semantics { paneTitle = tituloMenu }
                    .pointerInput(Unit) {
                        // Sigue al dedo hacia la izquierda; pasado el umbral se cierra.
                        val umbral = 60.dp.toPx()
                        detectHorizontalDragGestures(
                            onDragEnd = { if (arrastre < -umbral) cerrar() else arrastre = 0f },
                            onDragCancel = { arrastre = 0f }
                        ) { _, delta -> arrastre = (arrastre + delta).coerceAtMost(0f) }
                    }
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Cabecera: título y botón de cerrar.
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(tituloMenu, style = HeadlineMd, color = OnSurface,
                        modifier = Modifier.weight(1f).then(recordarFocoDeTitulo()).semantics {
                            customActions = listOf(CustomAccessibilityAction(L.t("Cerrar menú", "Close menu")) { cerrar(); true })
                        })
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(SurfaceContainerLow)
                            .clickable(role = Role.Button) { AppHaptics.impacto(); cerrar() }
                            .semantics { contentDescription = L.t("Cerrar menú", "Close menu") },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.Close, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp)) }
                }

                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 56.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    GrupoMenu { FilaPerfilMenu(cuenta, empresa.afiliacionPerfil) { AppHaptics.impacto(); activeSheet = DrawerSheet.DATOS_PERSONALES } }
                    GrupoMenu {
                        val idioma = L.idiomas.firstOrNull { it.codigo == L.codigo }?.nombre.orEmpty()
                        FilaMenu(Icons.Outlined.Language, L.t("Idioma", "Language"), detalle = idioma,
                            descripcion = L.f("Cambiar idioma. Idioma actual: {0}", "Change language. Current language: {0}", idioma),
                            modifier = Modifier.senableAccion("perfil.idioma") { AppHaptics.impacto(medio = true); activeSheet = DrawerSheet.IDIOMA })
                        DivisorMenu()
                        FilaMenu(Icons.Outlined.Notifications, L.t("Notificaciones", "Notifications")) { activeSheet = DrawerSheet.NOTIFICACIONES }
                        DivisorMenu()
                        FilaMenu(Icons.Outlined.Apartment, L.t("Ciudad", "City")) { activeSheet = DrawerSheet.CIUDAD }
                    }
                    GrupoMenu {
                        FilaMenu(Icons.Outlined.Settings, L.t("Ajustes", "Settings")) { activeSheet = DrawerSheet.AJUSTES }
                        DivisorMenu()
                        FilaMenu(Icons.Outlined.Headphones, L.t("Soporte", "Support")) { activeSheet = DrawerSheet.SOPORTE }
                        DivisorMenu()
                        FilaMenu(Icons.Outlined.Info, L.t("Sobre Nosotros", "About Us")) { activeSheet = DrawerSheet.SOBRE_NOSOTROS }
                        DivisorMenu()
                        // Se conserva el acceso a la pantalla de seguimiento.
                        FilaMenu(Icons.Outlined.LocationOn, L.t("Demo de seguimiento", "Tracking demo")) {
                            router.navigate(AppScreen.TrackingDemo); onClose()
                        }
                    }
                    GrupoMenu {
                        FilaMenu(Icons.AutoMirrored.Outlined.Logout, L.t("Cerrar Sesión", "Log out"), destructiva = true) { showLogoutConfirm = true }
                    }
                }
            }
        }
    }

    // Hoja de cada opción.
    activeSheet?.let { sheet ->
        val cerrarHoja = { activeSheet = null }
        when (sheet) {
            DrawerSheet.IDIOMA          -> com.example.rutautpnative.ui.components.SelectorIdiomaSheet(onCerrar = cerrarHoja)
            DrawerSheet.NOTIFICACIONES  -> com.example.rutautpnative.ui.screens.NotificacionesScreen(onCerrar = cerrarHoja)
            DrawerSheet.CIUDAD          -> CiudadSheet(onDismiss = cerrarHoja)
            DrawerSheet.AJUSTES         -> AjustesSheet(onDismiss = cerrarHoja)
            DrawerSheet.SOPORTE         -> SoporteSheet(onDismiss = cerrarHoja)
            DrawerSheet.SOBRE_NOSOTROS  -> SobreNosotrosSheet(onDismiss = cerrarHoja)
            DrawerSheet.DATOS_PERSONALES -> com.example.rutautpnative.ui.screens.DatosPersonalesSheet(onCerrar = cerrarHoja)
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(L.t("¿Te vas?", "Leaving?")) },
            text = { Text(L.t("Tendrás que volver a iniciar sesión para usar la app.", "You'll need to log in again to use the app.")) },
            confirmButton = {
                TextButton(onClick = {
                    PassiveTrackingCoordinator.setContribucionActivada(false)
                    showLogoutConfirm = false; cerrar()
                }) {
                    Text(L.t("Cerrar sesión", "Log out"), color = AppPrimary)
                }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text(L.t("Cancelar", "Cancel")) } }
        )
    }
}

enum class DrawerSheet { IDIOMA, NOTIFICACIONES, CIUDAD, AJUSTES, SOPORTE, SOBRE_NOSOTROS, DATOS_PERSONALES }

/** Grupo de filas con fondo de tarjeta (lista insetGrouped de iOS). */
@Composable
private fun GrupoMenu(contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SuperficieAgrupada), content = contenido)
}

@Composable
private fun DivisorMenu() {
    HorizontalDivider(Modifier.padding(start = 52.dp), color = OutlineVariant.copy(alpha = .4f))
}

/** Foto o iniciales, nombre, afiliación según la empresa y «Datos personales». */
@Composable
private fun FilaPerfilMenu(cuenta: com.example.rutautpnative.model.CuentaPerfil, afiliacion: String, alAbrir: () -> Unit) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    // La foto pudo cambiar en Datos personales: se vuelve a leer con cada revisión.
    val fotoPerfil by produceState<android.graphics.Bitmap?>(initialValue = null, com.example.rutautpnative.data.imagenes.ProfileImageStore.revision) {
        value = com.example.rutautpnative.data.imagenes.ProfileImageStore.cargar(contexto)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = alAbrir)
            .clearAndSetSemantics {
                contentDescription = L.t("Datos personales", "Personal details")
                stateDescription = cuenta.nombre + ", " + afiliacion
                role = Role.Button
                onClick { alAbrir(); true }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(SurfaceContainerLow), contentAlignment = Alignment.Center) {
            fotoPerfil?.let {
                androidx.compose.foundation.Image(bitmap = it.asImageBitmap(), contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } ?: Text(cuenta.iniciales, style = HeadlineXs, color = OnSurface)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(cuenta.nombre, style = HeadlineXs, color = OnSurface)
            Text(afiliacion, style = BodySm, color = AcentoInterfaz)
            Text(L.t("Datos personales", "Personal details"), style = BodySm, color = OnSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = .6f), modifier = Modifier.size(18.dp))
    }
}

/** Fila del menú: icono de acento, texto, detalle opcional y flecha. Sin
 *  [modifier] con su propio clic, abre con [onClick]. */
@Composable
private fun FilaMenu(icono: ImageVector, titulo: String, detalle: String? = null, destructiva: Boolean = false,
    descripcion: String? = null, modifier: Modifier? = null, onClick: () -> Unit = {}) {
    val accion = modifier ?: Modifier.clickable(role = Role.Button) {
        AppHaptics.impacto(); onClick()
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).then(accion)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                descripcion?.let { contentDescription = it }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icono, null, tint = if (destructiva) RojoPeligro else AcentoInterfaz, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyMd, color = if (destructiva) RojoPeligro else OnSurface)
            detalle?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = .6f), modifier = Modifier.size(18.dp))
    }
}

// Paneles de notificaciones
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificacionesSheet(onDismiss: () -> Unit) {
    var notifOn by remember { mutableStateOf(true) }
    var pausaSeleccionada by remember { mutableStateOf<String?>(null) }
    val pausas = listOf(
        L.t("30 minutos", "30 minutes"),
        L.t("1 hora", "1 hour"),
        L.t("3 horas", "3 hours"),
        L.t("Indefinido", "Indefinitely")
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.padding(20.dp)) {
            SheetHeader(Icons.Filled.Notifications, Tertiary, L.t("Notificaciones", "Notifications"))
            Spacer(Modifier.height(16.dp))
            Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow)) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(L.t("Activar notificaciones", "Enable notifications"), style = BodyMdMedium, color = OnSurface)
                        Text(L.t("Recibe alertas de rutas y reportes", "Get route and report alerts"), style = BodySm, color = OnSurfaceVariant)
                    }
                    Switch(checked = notifOn, onCheckedChange = { notifOn = it }, colors = SwitchDefaults.colors(checkedTrackColor = AppPrimary))
                }
            }
            if (notifOn) {
                Spacer(Modifier.height(16.dp))
                Text(L.t("PAUSAR NOTIFICACIONES", "PAUSE NOTIFICATIONS"), style = LabelCapsMd, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                pausas.forEach { pausa ->
                    val isSelected = pausaSeleccionada == pausa
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) PrimaryContainer.copy(alpha = 0.3f) else SurfaceContainerLow)
                            .clickable { pausaSeleccionada = if (isSelected) null else pausa }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            null, tint = if (isSelected) AppPrimary else OnSurfaceVariant, modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(pausa, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                        if (pausa == L.t("Indefinido", "Indefinitely")) Icon(Icons.Filled.Bedtime, null, tint = Secondary, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CiudadSheet(onDismiss: () -> Unit) {
    var ciudadSeleccionada by remember { mutableStateOf("Trujillo") }
    val ciudades = listOf("Lima", "Chiclayo", "Piura", "Cuzco", "Arequipa")

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.padding(20.dp)) {
            SheetHeader(Icons.Filled.LocationCity, Secondary, L.t("Ciudad", "City"))
            Spacer(Modifier.height(8.dp))
            Text(L.t("Selecciona tu ciudad para ver rutas y paraderos actualizados.", "Select your city to see updated routes and stops."), style = BodySm, color = OnSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            ciudades.forEach { ciudad ->
                val isSelected = ciudad == ciudadSeleccionada
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) PrimaryContainer.copy(alpha = 0.2f) else SurfaceContainerLow)
                        .clickable { ciudadSeleccionada = ciudad }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Business, null, tint = if (isSelected) AppPrimary else OnSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(ciudad, style = BodyMdMedium, color = OnSurface, modifier = Modifier.weight(1f))
                    if (isSelected) Icon(Icons.Filled.CheckCircle, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(L.t("Pronto añadiremos más ciudades.", "We'll add more cities soon."), style = BodyXs, color = OnSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AjustesSheet(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    // Conectado a TemaStore (persistido): es el ÚNICO control de tema real,
    // igual que en iOS (SideDrawer.swift). Lee el espejo en memoria para
    // reflejar el cambio al instante (sin depender del timing DataStore→Flow).
    val isDark = TemaStore.oscuroActual

    //----Contribución (baliza del pasajero, puerto del AjustesSheet iOS)----
    val canalConfigurado by PassiveTrackingCoordinator.publicadorConfigurado.collectAsState()
    val contribuyendo by PassiveTrackingCoordinator.consentimiento.collectAsState()
    val mensajeContribucion by PassiveTrackingCoordinator.mensajeEstado.collectAsState()
    var mostrarDialogoConsentimiento by remember { mutableStateOf(false) }
    //----Temática y sede de trabajo (puerto del AjustesSheet iOS)----
    var mostrarTematicas by remember { mutableStateOf(false) }

    // Permisos juntos (ubicación + actividad física): la baliza necesita la
    // ubicación; la actividad degrada a "unknown" si se niega, no bloquea.
    val lanzadorPermisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val ubicacion = permisos[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permisos[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ubicacion) {
            PassiveTrackingCoordinator.setContribucionActivada(true)
        } else {
            PassiveTrackingCoordinator.setContribucionActivada(false)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.padding(20.dp)) {
            SheetHeader(Icons.Filled.Settings, OnSurfaceVariant, L.t("Ajustes", "Settings"))
            Text(L.t("Micros visibles en el mapa", "Buses visible on the map"), style = BodyMdMedium, color = OnSurface)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val prefs = com.example.rutautpnative.data.tracking.MapVehiclePreferences
                prefs.opciones.forEach { limite ->
                    FilterChip(selected = prefs.limite == limite, onClick = { prefs.establecer(limite) },
                        label = { Text(prefs.titulo(limite)) })
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(L.t("APARIENCIA", "APPEARANCE"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(false to L.t("Claro", "Light") to Icons.Filled.LightMode, true to L.t("Oscuro", "Dark") to Icons.Filled.DarkMode).forEach { (pair, icon) ->
                    val (mode, label) = pair
                    val isSelected = isDark == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) PrimaryContainer else SurfaceContainerLow)
                            .clickable { scope.launch { TemaStore.establecerOscuro(mode) } }
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(icon, null, tint = if (isSelected) OnPrimaryContainer else OnSurface, modifier = Modifier.size(28.dp))
                            Text(label, style = BodyMdMedium, color = if (isSelected) OnPrimaryContainer else OnSurface)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))

            //----Empresa y sede de trabajo (SelectorEmpresa del AjustesSheet iOS fc8563a)----
            Text(L.t("PERSONALIZACIÓN", "PERSONALIZATION"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SelectorEmpresa(onAbrir = { mostrarTematicas = true })
            Spacer(Modifier.height(24.dp))

            //----Contribución: "Ayudar con ubicaciones"----
            Text(L.t("CONTRIBUCIÓN", "CONTRIBUTION"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            if (!canalConfigurado) {
                // Sin broker configurado: el toggle queda deshabilitado con su
                // explicación (igual que el iOS con el Scheme sin variables).
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CloudOff, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(L.t("Ayudar con ubicaciones", "Help with locations"), style = BodyMdMedium, color = OnSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            Switch(checked = false, onCheckedChange = null, enabled = false)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            L.t(
                                "Configura una cuenta para este teléfono en Perfil → Conexión de transporte.",
                                "Set up an account for this phone in Profile → Transport connection."
                            ),
                            style = BodyXs, color = OnSurfaceVariant
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L.t("Ayudar con ubicaciones", "Help with locations"), style = BodyMdMedium, color = OnSurface)
                        Text(
                            if (contribuyendo) mensajeContribucion
                            else L.t("Comparte ubicaciones de tus viajes vinculadas a una sesión y tu cuenta MQTT.", "Share trip locations linked to a session and your MQTT account."),
                            style = BodyXs, color = OnSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = contribuyendo,
                        onCheckedChange = { activar ->
                            if (activar) {
                                // Consentimiento explícito ANTES de encender
                                // GPS/detección (igual que el confirmationDialog iOS).
                                mostrarDialogoConsentimiento = true
                            } else {
                                PassiveTrackingCoordinator.setContribucionActivada(false)
                            }
                        }
                    )
                }

                if (contribuyendo) {
                    Spacer(Modifier.height(10.dp))
                    SelectorSegundoPlano()
                }

                //----Viaje de prueba (demo del circuito completo)----
                // En iOS forzar un abordaje era una variable de DEBUG; aqui
                // es un boton: recorre una linea real con GPS sintetico y
                // publica observaciones REALES por MQTT.
                Spacer(Modifier.height(10.dp))
                val demoActivo by PassiveTrackingCoordinator.demoActivo.collectAsState()
                OutlinedButton(
                    onClick = {
                        if (demoActivo) PassiveTrackingCoordinator.detenerViajeDemo()
                        else PassiveTrackingCoordinator.iniciarViajeDemo()
                    },
                    enabled = contribuyendo,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        if (demoActivo) Icons.Filled.StopCircle else Icons.Filled.PlayCircle,
                        null, tint = AppPrimary, modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (demoActivo) L.t("Detener viaje de prueba", "Stop test ride")
                        else L.t("Simular un viaje de prueba", "Simulate a test ride"),
                        style = BodyMdMedium, color = AppPrimary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    L.t(
                        "Recorre una línea real con GPS sintético: la app detecta el abordaje, publica observaciones reales y — con el agregador o el backend corriendo — el bus aparece en vivo en el mapa. Termina solo con el descenso simulado (~2 min).",
                        "Rides a real line with synthetic GPS: the app detects boarding, publishes real observations and — with the aggregator or backend running — the bus shows up live on the map. Ends on its own with the simulated alighting (~2 min)."
                    ),
                    style = BodyXs, color = OnSurfaceVariant
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (mostrarTematicas) {
        SelectorTematicasSheet(onCerrar = { mostrarTematicas = false })
    }

    if (mostrarDialogoConsentimiento) {
        AlertDialog(
            onDismissRequest = { mostrarDialogoConsentimiento = false },
            title = { Text(L.t("Ayudar con ubicaciones", "Help with locations")) },
            text = {
                Text(
                    L.t(
                        "Solo tras confirmar un viaje se enviarán ubicación, fecha, ruta y datos de movimiento al servicio configurado, asociados a la cuenta de esta instalación y al identificador del viaje. La cuenta permite relacionar distintos viajes. El servidor puede conservar un historial sin borrado automático, según su configuración. Por defecto, el envío se pausa en segundo plano o con la pantalla bloqueada; puedes permitir que continúe durante tus viajes. Desactivar detiene futuros envíos; no borra lo recibido.",
                        "Only after confirming a trip will location, time, route and motion data be sent to the configured service, linked to this installation's account and the trip identifier. The account allows different trips to be linked. Depending on its configuration, the server may keep a history without automatic deletion. By default, uploads pause in the background or while the screen is locked; you can allow them to continue during your trips. Turning this off stops future uploads; it does not delete data already received."
                    ),
                    style = BodySm
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    mostrarDialogoConsentimiento = false
                    lanzadorPermisos.launch(arrayOf(
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION,
                        android.Manifest.permission.ACTIVITY_RECOGNITION
                    ))
                }) {
                    Text(L.t("Activar", "Enable"))
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarDialogoConsentimiento = false }) {
                    Text(L.t("Cancelar", "Cancel"))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoporteSheet(onDismiss: () -> Unit) {
    val faqs = listOf(
        Triple(Icons.Filled.Warning,    L.t("¿Cómo reporto un incidente?", "How do I report an incident?"),
                                            L.t("Toca el botón REPORTAR en el mapa o en Seguridad y describe la situación.", "Tap the REPORT button on the map or in Safety and describe the situation.")),
        Triple(Icons.Filled.Bookmark,   L.t("¿Cómo guardo un lugar?", "How do I save a place?"),
                                            L.t("En la pantalla de Guardado, presiona + Añadir y completa los datos.", "On the Saved screen, tap + Add and fill in the details.")),
        Triple(Icons.Filled.LocationOn, L.t("¿Cómo cambio mi destino?", "How do I change my destination?"),
                                            L.t("En el mapa, toca los chips de Casa / UTP / Trabajo para cambiar rápido.", "On the map, tap the Home / UTP / Work chips to change quickly.")),
        Triple(Icons.Filled.Refresh,    L.t("¿Cómo actualizo una ruta?", "How do I update a route?"),
                                            L.t("Las rutas se actualizan automáticamente cada pocos segundos.", "Routes update automatically every few seconds."))
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
            SheetHeader(Icons.Filled.Headphones, Secondary, L.t("Soporte", "Support"))
            Spacer(Modifier.height(16.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = AppPrimary)) {
                Icon(Icons.Filled.Message, null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(L.t("Contactar Soporte Técnico", "Contact Technical Support"), style = HeadlineSm, color = Color.White)
            }
            Spacer(Modifier.height(16.dp))
            Text(L.t("PREGUNTAS FRECUENTES", "FREQUENTLY ASKED QUESTIONS"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            faqs.forEach { (icon, pregunta, respuesta) ->
                var expanded by remember { mutableStateOf(false) }
                Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = SurfaceContainerLow), modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, tint = AppPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(pregunta, style = BodyMdMedium, color = OnSurface, modifier = Modifier.weight(1f))
                            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = OnSurfaceVariant)
                        }
                        if (expanded) {
                            Spacer(Modifier.height(8.dp))
                            Text(respuesta, style = BodySm, color = OnSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SobreNosotrosSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(96.dp).clip(CircleShape).background(Brush.linearGradient(listOf(AppPrimary, PrimaryContainer, Tertiary))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.DirectionsBus, null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("Ruta UTP Trujillo", style = HeadlineMd, color = OnSurface)
            Box(modifier = Modifier.clip(CircleShape).background(SurfaceContainerLow).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("v${com.example.rutautpnative.BuildConfig.VERSION_NAME} (${com.example.rutautpnative.BuildConfig.VERSION_CODE})", style = LabelCapsMd, color = OnSurfaceVariant)
            }
            Spacer(Modifier.height(20.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(L.t("SOBRE LA APP", "ABOUT THE APP"), style = LabelCapsMd, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text(L.t("Aplicación que ayuda a los estudiantes de la UTP Trujillo a encontrar rutas de micros y combis hacia el campus. Incluye lugares guardados, reportes comunitarios y seguimiento en tiempo real.", "An app that helps UTP Trujillo students find bus and combi routes toward campus. Includes saved places, community reports and real-time tracking."), style = BodyMd, color = OnSurface)
                Spacer(Modifier.height(16.dp))
                Text(L.t("EQUIPO DE DESARROLLO", "DEVELOPMENT TEAM"), style = LabelCapsMd, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                listOf(L.t("Diseño y desarrollo", "Design & development") to "Joaquín Díaz", L.t("Curso", "Course") to "Productos y Servicios - Ciclo 7", L.t("Institución", "Institution") to "UTP Trujillo").forEach { (rol, nombre) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(rol, style = BodySm, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(nombre, style = BodySmMedium, color = OnSurface)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SheetHeader(icon: ImageVector, iconColor: Color, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(iconColor.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(20.dp))
        }
        Text(title, style = HeadlineMd, color = OnSurface)
    }
}
