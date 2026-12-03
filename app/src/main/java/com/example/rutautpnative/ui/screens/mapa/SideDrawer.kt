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

    // La confirmación final vive dentro de la hoja (CerrarSesionSheet de iOS).
    if (showLogoutConfirm) CerrarSesionSheet(
        onCancelar = { showLogoutConfirm = false },
        onConfirmar = {
            PassiveTrackingCoordinator.setContribucionActivada(false)
            showLogoutConfirm = false; cerrar()
        }
    )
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
