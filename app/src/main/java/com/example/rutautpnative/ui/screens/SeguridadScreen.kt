package com.example.rutautpnative.ui.screens

import android.content.Intent
import android.net.Uri
import com.example.rutautpnative.data.imagenes.CacheFotosComunidad
import com.example.rutautpnative.data.imagenes.decodificarReducida
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Map
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.rutautpnative.ui.components.AlEstarVisible
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.navigation.DestinoPendiente
import com.example.rutautpnative.ui.components.BottomNavBar
import com.example.rutautpnative.ui.components.Signable
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

@Composable
fun SeguridadScreen(router: AppRouter, viewModel: SeguridadViewModel = viewModel()) {
    val rutas by viewModel.rutas.collectAsState()
    AlEstarVisible({}, viewModel::pausarPantalla)
    val cargandoParaderos by viewModel.cargandoParaderos.collectAsState()
    val errorParaderos by viewModel.errorParaderos.collectAsState()
    val context = LocalContext.current
    var seccion by rememberSaveable { mutableIntStateOf(0) }
    val scrollAyuda = rememberLazyListState()
    val scrollComunidad = rememberScrollState()
    val borderColor = OutlineVariant.copy(alpha = 0.25f)
    var showReportarSheet by remember { mutableStateOf(false) }
    var mostrarCambiosRuta by remember { mutableStateOf(false) }
    var showLlamarDialog by remember { mutableStateOf(false) }
    var mostrarParaderos by remember { mutableStateOf(false) }
    var mostrarContacto by remember { mutableStateOf(false) }
    var showPublicarComunidad by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Eventos de búsqueda de zonas de referencia (una sola vez cada uno).
    LaunchedEffect(Unit) {
        viewModel.zonaEventos.collect { evento ->
            when (evento) {
                is ZonaEvento.Exito -> {
                    router.destinoPendiente = DestinoPendiente(evento.titulo, evento.lat, evento.lon)
                    router.navigate(AppScreen.MapaPrincipal)
                }
                ZonaEvento.SinResultados ->
                    snackbarHostState.showSnackbar(L.t("No encontramos esta ubicación.", "We couldn't find this location."))
                ZonaEvento.Fallo ->
                    snackbarHostState.showSnackbar(L.t("No pudimos buscar el lugar. Revisa tu conexión.", "We couldn't search for the place. Check your connection."))
            }
        }
    }

    Scaffold(containerColor = AppBackground, contentWindowInsets = WindowInsets(0, 0, 0, 0), bottomBar = { BottomNavBar(router) }, snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            com.example.rutautpnative.ui.components.CabeceraSeccion(L.t("Seguridad", "Safety"), Icons.Filled.Shield)
            SaludoSeguridad()
            com.example.rutautpnative.ui.components.SelectorSeccion(listOf(
                com.example.rutautpnative.ui.components.OpcionSeccion(L.t("Ayuda", "Help"), Icons.Filled.HealthAndSafety),
                com.example.rutautpnative.ui.components.OpcionSeccion(L.t("Comunidad", "Community"), Icons.Filled.People)), seccion) { seccion = it }
            if (seccion == 0) {
                LazyColumn(Modifier.weight(1f), state = scrollAyuda, contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    item(key = "rapida") {
                        AyudaRapidaSeguridad(onEmergencia = { showLlamarDialog = true },
                            onEditarContacto = { mostrarContacto = true }, onReportar = { showReportarSheet = true })
                    }
                    item(key = "cercana") { AyudaCercanaCategorias(router) }
                    item(key = "paraderos") {
                        RutasSegurasSection(cargandoParaderos, errorParaderos,
                            { viewModel.cargarRutas(reintentar = true) }, { mostrarParaderos = true })
                    }
                    item(key = "avisos") { AvisosLineasSeguridad(router, rutas) }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(scrollComunidad).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    ComunidadSection(viewModel, onAnadir = { showPublicarComunidad = true })
                }
            }
        }
    }

    if (mostrarContacto) ContactoEmergenciaSheet { mostrarContacto = false }

    // Dialogs & sheets
    if (showLlamarDialog) {
        AlertDialog(
            onDismissRequest = { showLlamarDialog = false },
            title = { Text(L.t("Llamar al 105", "Call 105")) },
            text = { Text(L.t("Se abrirá la aplicación de teléfono para llamar a la central de emergencias.", "The phone app will open to call the emergency line.")) },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:105"))
                    context.startActivity(intent)
                    showLlamarDialog = false
                }) { Text(L.t("Llamar", "Call")) }
            },
            dismissButton = { TextButton(onClick = { showLlamarDialog = false }) { Text(L.t("Cancelar", "Cancel")) } }
        )
    }

    if (showReportarSheet) {
        com.example.rutautpnative.ui.components.ReportarIncidenteSheet(
            onDismiss = { showReportarSheet = false },
            onAbrirCambios = { showReportarSheet = false; mostrarCambiosRuta = true }
        )
    }

    if (mostrarCambiosRuta) {
        RouteChangesSheet(onDismiss = { mostrarCambiosRuta = false })
    }

    if (showPublicarComunidad) {
        PublicarComunidadSheet(onDismiss = { showPublicarComunidad = false })
    }

    if (mostrarParaderos) {
        ParaderosIluminadosScreen(rutas = rutas, router = router, onCerrar = { mostrarParaderos = false })
    }
}

//----Paraderos (paraderosSection y AccesoParaderos de iOS)----
// Título con bus, estados de carga y una tarjeta que abre el mapa de paraderos.
@Composable
internal fun RutasSegurasSection(
    cargando: Boolean,
    error: String?,
    onReintentar: () -> Unit,
    onOpenParaderos: () -> Unit
) {
    val textoGrande = LocalDensity.current.fontScale >= 1.5f
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.DirectionsBus, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
            Signable(clave = "rutas.paraderos", es = "Paraderos", en = "Stops", style = HeadlineSm, color = OnSurface)
        }
        if (cargando) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = OnSurfaceVariant)
            Text(L.t("Cargando paraderos…", "Loading stops…"), style = BodySm, color = OnSurfaceVariant)
        } else if (error != null) {
            Text(error, style = BodySm, color = AppError)
            OutlinedButton(onClick = onReintentar) { Text(L.t("Reintentar", "Retry")) }
        }
        val contenido: @Composable () -> Unit = {
            Box(Modifier.size(56.dp).clip(CircleShape).background(SurfaceContainerHigh), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Map, null, tint = AcentoInterfaz, modifier = Modifier.size(28.dp))
            }
        }
        val textos: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(L.t("Explorar paraderos", "Explore stops"), style = HeadlineXs, color = OnSurface)
                Text(L.t("Encuentra tu próxima parada", "Find your next stop"), style = BodySm, color = OnSurfaceVariant)
            }
        }
        val modificador = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SuperficieAgrupada)
            .clickable(role = Role.Button) { com.example.rutautpnative.ui.components.AppHaptics.impacto(); onOpenParaderos() }
            .semantics(mergeDescendants = true) { contentDescription = L.t("Explorar el mapa de paraderos", "Explore the bus stop map") }
            .padding(18.dp)
        if (textoGrande) Column(modificador, verticalArrangement = Arrangement.spacedBy(14.dp)) { contenido(); textos() }
        else Row(modificador, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            contenido()
            Box(Modifier.weight(1f)) { textos() }
            Icon(Icons.Filled.ChevronRight, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
        }
    }
}

//----Imagen de foto de comunidad desde assets (decodificacion en background)----
@Composable
internal fun FotoComunidadImagen(asset: String, modifier: Modifier = Modifier, ajustar: Boolean = false) {
    val contexto = LocalContext.current
    // Reducida a ~1200 px y guardada en caché: la foto más grande mide 3761×2821
    // (~42 MB a tamaño completo) y la lista se vuelve a dibujar al desplazarse.
    fun cargar(): android.graphics.Bitmap? = CacheFotosComunidad.obtener(asset) ?: try {
        decodificarReducida(1200) { contexto.assets.open("comunidad/" + asset + ".jpg") }
            ?.also { CacheFotosComunidad.guardar(asset, it) }
    } catch (_: java.io.IOException) { null }
    val inspeccion = androidx.compose.ui.platform.LocalInspectionMode.current
    val bitmap = if (inspeccion) remember(asset) { cargar() } else {
        val cargada by androidx.compose.runtime.produceState(initialValue = CacheFotosComunidad.obtener(asset), asset) {
            if (value == null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { cargar() }
        }
        cargada
    }
    Box(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(SurfaceContainerHigh)) {
        bitmap?.let { bmp ->
            androidx.compose.foundation.Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = if (ajustar) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } ?: run {
            // Cargando: placeholder sutil centrado.
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = OnSurfaceVariant)
            }
        }
    }
}

// ReportarSheet: unificado en ui/components/ReportarIncidenteSheet.kt (L10).
