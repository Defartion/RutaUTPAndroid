package com.example.rutautpnative.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.rutautpnative.data.gtfs.ParaderosIluminados
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.model.ReporteComunidad
import com.example.rutautpnative.model.TipoReporte
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.navigation.DestinoPendiente
import com.example.rutautpnative.ui.components.BottomNavBar
import com.example.rutautpnative.ui.components.Signable
import com.example.rutautpnative.ui.components.iconoParaCategoria
import com.example.rutautpnative.ui.components.senableAccion
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.model.LatLng
import java.util.Calendar

@Composable
fun SeguridadScreen(router: AppRouter, viewModel: SeguridadViewModel = viewModel()) {
    val rutas by viewModel.rutas.collectAsState()
    AlEstarVisible(viewModel::iniciarRelojComunidad, viewModel::pausarPantalla)
    val cargandoParaderos by viewModel.cargandoParaderos.collectAsState()
    val errorParaderos by viewModel.errorParaderos.collectAsState()
    val context = LocalContext.current
    var seccion by rememberSaveable { mutableIntStateOf(0) }
    val scrollAyuda = rememberScrollState()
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
            Column(Modifier.weight(1f).verticalScroll(if (seccion == 0) scrollAyuda else scrollComunidad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (seccion == 0) {
                    AyudaRapidaSeguridad(onEmergencia = { showLlamarDialog = true }, onEditarContacto = { mostrarContacto = true }, onReportar = { showReportarSheet = true })
                    // Orden de iOS: accesos rápidos, «Cerca de ti», Paraderos y avisos.
                    AyudaCercanaCategorias(router)
                    RutasSegurasSection(cargandoParaderos, errorParaderos, { viewModel.cargarRutas(reintentar = true) }, { mostrarParaderos = true })
                    AvisosLineasSeguridad(router, rutas)
                } else {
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
    fun cargar(): android.graphics.Bitmap? = try {
        contexto.assets.open("comunidad/" + asset + ".jpg").use { android.graphics.BitmapFactory.decodeStream(it) }
    } catch (_: java.io.IOException) { null }
    val inspeccion = androidx.compose.ui.platform.LocalInspectionMode.current
    val bitmap = if (inspeccion) remember(asset) { cargar() } else {
        val cargada by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, asset) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { cargar() }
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

//----Detalle de la publicación (ReporteDetailSheet iOS)----
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetalleReporteSheet(
    reporte: ReporteComunidad,
    utiles: Int,
    noUtiles: Int,
    onCerrar: () -> Unit,
    viewModel: SeguridadViewModel,
    comentarAlAbrir: Boolean = false
) {
    var visor by remember { mutableStateOf(false) }
    var reportar by remember { mutableStateOf(false) }
    val reportes by viewModel.reportes.collectAsState()
    val reportado = reporte.id in reportes
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Publicación de demostración", "Demo post"), style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f))
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
            }
            Spacer(Modifier.height(10.dp))
            // Cabecera (avatar, autor ficticio, tipo).
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(reporte.avatarColor), contentAlignment = Alignment.Center) {
                    Text(reporte.iniciales, style = LabelCapsMd, color = reporte.avatarForeground)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(reporte.nombre, style = BodyMdMedium, color = OnSurface)
                    Text(reporte.tiempoLocalizado, style = LabelCapsSm, color = OnSurfaceVariant)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(reporte.tipo.background).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(reporte.tipo.etiqueta, style = LabelCapsSm, color = reporte.tipo.foreground)
                }
            }
            Spacer(Modifier.height(12.dp))
            // Cuerpo completo.
            Text(reporte.cuerpoLocalizado, style = BodyMd, color = OnSurface)
            // Foto con ATRIBUCION y enlaces a fuente/licencia.
            reporte.foto?.let { foto ->
                Spacer(Modifier.height(14.dp))
                FotoComunidadImagen(asset = foto.asset, modifier = Modifier.fillMaxWidth().height(220.dp).clickable { visor = true })
                Spacer(Modifier.height(8.dp))
                Text(foto.descripcionLocalizada, style = BodyXs, color = OnSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(foto.atribucion, style = BodyXs, color = OnSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                val contexto = LocalContext.current
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        L.t("Ver fuente", "View source"),
                        style = BodyXsMedium,
                        color = AppPrimary,
                        modifier = Modifier.clickable {
                            try {
                                contexto.startActivity(
                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(foto.fuente))
                                )
                            } catch (e: Exception) { }
                        }
                    )
                    foto.licenciaURL?.let { url ->
                        Text(
                            foto.licencia ?: "",
                            style = BodyXsMedium,
                            color = AppPrimary,
                            modifier = Modifier.clickable {
                                try {
                                    contexto.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                    )
                                } catch (e: Exception) { }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    L.t(
                        "Autor ficticio. La foto de archivo pertenece a su respectivo titular.",
                        "Fictional author. The archive photo belongs to its respective holder."
                    ),
                    style = BodyXs, color = OnSurfaceVariant
                )
            }
            Spacer(Modifier.height(14.dp))
            // Votos.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(L.f("Útil ({0})", "Useful ({0})", (utiles).toString()), style = BodySmMedium, color = OnSurface)
                Text(L.f("No útil ({0})", "Not useful ({0})", (noUtiles).toString()), style = BodySmMedium, color = OnSurfaceVariant)
            }
            TextButton(onClick = { if (reportado) viewModel.retirarReporte(reporte.id) else reportar = true }) {
                Icon(if (reportado) Icons.Filled.OutlinedFlag else Icons.Filled.Flag, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (reportado) L.t("Retirar reporte", "Withdraw report") else L.t("Reportar publicación", "Report post"))
            }
            Spacer(Modifier.height(14.dp))
            // Comentarios demo DETERMINISTAS (semilla por UUID del reporte).
            val comentarios = remember(reporte.id) { comentariosDemo(reporte) }
            if (comentarios.isNotEmpty()) {
                Text(L.t("COMENTARIOS", "COMMENTS"), style = LabelCapsMd, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                comentarios.forEach { comentario ->
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(SurfaceContainerHigh), contentAlignment = Alignment.Center) {
                            Text(comentario.first, style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp), color = OnSurfaceVariant)
                        }
                        Column {
                            Text(comentario.second, style = BodySm, color = OnSurface)
                            Text(comentario.third, style = BodyXs, color = OnSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (visor) reporte.foto?.let { foto -> VisorFotoComunidad(foto) { visor = false } }
    // Al ocultarla, el detalle se cierra: la publicación ya no está en el feed.
    if (reportar) FlujoReportePublicacion(reporte, viewModel, onCerrar = { reportar = false }) { oculta -> if (oculta) onCerrar() }
}

/// Comentarios de ejemplo deterministas por publicacion (semilla del UUID,
/// iOS idem: los mismos comentarios para el mismo reporte, siempre).
private fun comentariosDemo(reporte: ReporteComunidad): List<Triple<String, String, String>> {
    val semilla = kotlin.math.abs(reporte.id.hashCode())
    val autores = listOf("MC" to "Marco C.", "JS" to "Julia S.", "RB" to "Rosa B.", "TA" to "Tomás A.")
    val textos = listOf(
        L.t("Gracias por avisar, justo iba a salir.", "Thanks for the heads-up, I was just leaving.") to L.t("HACE 2 MIN", "2 MIN AGO"),
        L.t("Me pasó lo mismo ayer por esa zona.", "The same happened to me yesterday near there.") to L.t("HACE 5 MIN", "5 MIN AGO"),
        L.t("Confirmado, sigo esa ruta todos los días.", "Confirmed, I take that route every day.") to L.t("HACE 10 MIN", "10 MIN AGO"),
        L.t("¿Hay desvío por otra avenida?", "Is there a detour via another avenue?") to L.t("HACE 15 MIN", "15 MIN AGO")
    )
    val cantidad = 2 + semilla % 3   // 2 a 4 comentarios
    return (0 until cantidad).map { i ->
        val autor = autores[(semilla + i) % autores.size]
        val texto = textos[(semilla + i * 7) % textos.size]
        Triple(autor.first, texto.first, texto.second)
    }
}

// ReportarSheet: unificado en ui/components/ReportarIncidenteSheet.kt (L10).
