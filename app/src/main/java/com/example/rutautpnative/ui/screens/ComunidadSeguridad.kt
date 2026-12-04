package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rutautpnative.model.FotoComunidad
import com.example.rutautpnative.model.ReporteComunidad
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.Signable
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Comunidad de Seguridad (SeguridadComunidad.swift de iOS)----
// Publicaciones de demostración de Trujillo con votos, comentarios de la
// sesión, foto de referencia y reporte de publicaciones.

@Composable
internal fun ComunidadSection(viewModel: SeguridadViewModel, onAnadir: () -> Unit) {
    val votos by viewModel.votosComunidad.collectAsState()
    val reportes by viewModel.reportes.collectAsState()
    val ocultas by viewModel.ocultas.collectAsState()
    val comentarios by viewModel.comentarios.collectAsState()
    var reporteDetalle by remember { mutableStateOf<ReporteComunidad?>(null) }
    var comentarAlAbrir by remember { mutableStateOf(false) }
    var reportando by remember { mutableStateOf<ReporteComunidad?>(null) }
    var retirando by remember { mutableStateOf<ReporteComunidad?>(null) }
    var visorFoto by remember { mutableStateOf<FotoComunidad?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Groups, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                Column {
                    Signable(clave = "seguridad.comunidad", es = "Comunidad", en = "Community", style = HeadlineSm, color = OnSurface)
                    Text(L.t("Trujillo · publicaciones de demostración", "Trujillo · demo posts"), style = BodySm, color = OnSurfaceVariant)
                }
            }
            TextButton(onClick = onAnadir, modifier = Modifier.semantics { contentDescription = L.t("Añadir publicación a la comunidad", "Add a community post") }) {
                Text(L.t("AÑADIR", "ADD"), style = LabelCapsSm, color = AcentoInterfaz)
            }
        }
        com.example.rutautpnative.data.ComunidadDatos.publicaciones.forEach { r ->
            if (r.id in ocultas) TarjetaOculta(r.nombre) { AppHaptics.seleccion(); viewModel.mostrar(r.id) }
            else ReporteCard(
                reporte = r,
                votoActual = votos[r.id],
                utiles = viewModel.utilesMostrados(r),
                noUtiles = viewModel.noUtilesMostrados(r),
                onVotar = { voto -> AppHaptics.seleccion(); viewModel.votar(r.id, voto) },
                onAbrirDetalle = { comentarAlAbrir = false; reporteDetalle = r },
                reportada = r.id in reportes,
                onReportar = { if (r.id in reportes) retirando = r else reportando = r },
                onAmpliarFoto = { visorFoto = r.foto },
                comentarios = r.comentarios + comentarios[r.id].orEmpty().size,
                onComentar = { comentarAlAbrir = true; reporteDetalle = r }
            )
        }
    }

    reporteDetalle?.let { r ->
        DetalleReporteSheet(
            reporte = r,
            utiles = viewModel.utilesMostrados(r),
            noUtiles = viewModel.noUtilesMostrados(r),
            onCerrar = { reporteDetalle = null },
            viewModel = viewModel,
            comentarAlAbrir = comentarAlAbrir
        )
    }
    reportando?.let { r -> FlujoReportePublicacion(r, viewModel, onCerrar = { reportando = null }) }
    visorFoto?.let { VisorFotoComunidad(it) { visorFoto = null } }
    retirando?.let { r -> DialogoRetirarReporte(onRetirar = { viewModel.retirarReporte(r.id); AppHaptics.seleccion() }, onCerrar = { retirando = null }) }
}

/** «Ya reportaste esta publicación»: retirar el reporte o cancelar. */
@Composable
internal fun DialogoRetirarReporte(onRetirar: () -> Unit, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(L.t("Ya reportaste esta publicación", "You already reported this post")) },
        confirmButton = { TextButton(onClick = { onRetirar(); onCerrar() }) { Text(L.t("Retirar reporte", "Withdraw report"), color = AppError) } },
        dismissButton = { TextButton(onClick = onCerrar) { Text(L.t("Cancelar", "Cancel")) } }
    )
}

/** Fondo de tarjeta de iOS: blanco, esquinas de 22 y borde muy suave. */
private fun Modifier.fondoTarjetaComunidad(): Modifier = this
    .fillMaxWidth()
    .clip(RoundedCornerShape(22.dp))
    .background(SurfaceContainerLowest)
    .border(0.5.dp, OutlineVariant.copy(alpha = .20f), RoundedCornerShape(22.dp))

//----Tarjeta de una publicación----
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReporteCard(
    reporte: ReporteComunidad,
    votoActual: VotoComunidad?,
    utiles: Int,
    noUtiles: Int,
    onVotar: (VotoComunidad) -> Unit,
    onAbrirDetalle: () -> Unit,
    reportada: Boolean = false,
    onReportar: (() -> Unit)? = null,
    onAmpliarFoto: (() -> Unit)? = null,
    comentarios: Int = reporte.comentarios,
    onComentar: () -> Unit = onAbrirDetalle
) {
    var menu by remember { mutableStateOf(false) }
    val tituloReporte = if (reportada) L.t("Retirar reporte", "Withdraw report") else L.t("Reportar publicación", "Report post")
    Column(
        Modifier.fondoTarjetaComunidad()
            .semantics {
                // Las mismas acciones que la tarjeta ofrece al tacto (iOS).
                customActions = listOfNotNull(
                    CustomAccessibilityAction(L.t("Me gusta", "Like")) { onVotar(VotoComunidad.UTIL); true },
                    CustomAccessibilityAction(L.t("No me gusta", "Dislike")) { onVotar(VotoComunidad.NO_UTIL); true },
                    CustomAccessibilityAction(L.t("Comentar", "Comment")) { onComentar(); true },
                    onAmpliarFoto?.takeIf { reporte.foto != null }?.let { a -> CustomAccessibilityAction(L.t("Ver foto", "View photo")) { a(); true } },
                    onReportar?.let { a -> CustomAccessibilityAction(tituloReporte) { a(); true } }
                )
            }
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabecera y texto: tocar abre la publicación; mantener pulsado, el menú.
        Box {
            Column(
                Modifier.fillMaxWidth()
                    .combinedClickable(
                        onClickLabel = L.t("Ver publicación", "View post"),
                        onLongClick = { AppHaptics.impacto(); menu = true },
                        onClick = onAbrirDetalle
                    )
                    .semantics(mergeDescendants = true) { contentDescription = L.t("Publicación de ", "Post by ") + reporte.nombre },
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(reporte.avatarColor), contentAlignment = Alignment.Center) {
                        Text(reporte.iniciales, style = LabelCapsMd, color = reporte.avatarForeground)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(reporte.nombre, style = BodyMdMedium, color = OnSurface)
                        Text(reporte.tiempoLocalizado, style = LabelCapsSm, color = OnSurfaceVariant)
                    }
                    EtiquetaTipo(reporte, LabelCapsSm, 4)
                }
                Text(reporte.cuerpoLocalizado, style = BodyMd.copy(fontSize = 15.sp, lineHeight = 21.sp), color = OnSurface,
                    maxLines = 4, overflow = TextOverflow.Ellipsis)
                if (reportada) EtiquetaReportada()
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(L.t("Ver publicación", "View post")) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Chat, null) }, onClick = { menu = false; onAbrirDetalle() })
                if (reporte.foto != null && onAmpliarFoto != null) DropdownMenuItem(text = { Text(L.t("Ver foto", "View photo")) },
                    leadingIcon = { Icon(Icons.Outlined.Image, null) }, onClick = { menu = false; onAmpliarFoto() })
                if (onReportar != null) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(tituloReporte, color = if (reportada) OnSurface else AppError) },
                        leadingIcon = { Icon(if (reportada) Icons.Outlined.OutlinedFlag else Icons.Outlined.Flag, null, tint = if (reportada) OnSurface else AppError) },
                        onClick = { menu = false; onReportar() })
                }
            }
        }
        // Fuera de la zona de la tarjeta: tocar la foto la abre ampliada.
        reporte.foto?.let { foto -> FotoReporte(foto, detalle = false, onAmpliar = onAmpliarFoto) }
        HorizontalDivider(color = OutlineVariant.copy(alpha = .2f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VotoCapsula(VotoComunidad.UTIL, votoActual == VotoComunidad.UTIL, utiles, detalle = false) { onVotar(VotoComunidad.UTIL) }
            VotoCapsula(VotoComunidad.NO_UTIL, votoActual == VotoComunidad.NO_UTIL, noUtiles, detalle = false) { onVotar(VotoComunidad.NO_UTIL) }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClickLabel = L.t("Ver y añadir comentarios", "Read and add comments"), onClick = onComentar)
                    .clearAndSetSemantics { contentDescription = L.f("{0} comentarios", "{0} comments", comentarios.toString()); role = Role.Button }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = OnSurfaceVariant, modifier = Modifier.size(15.dp))
                Text("$comentarios", style = BodySm, color = OnSurfaceVariant)
            }
        }
    }
}

/** Tipo de la publicación en mayúsculas sobre su color. */
@Composable
internal fun EtiquetaTipo(reporte: ReporteComunidad, estilo: androidx.compose.ui.text.TextStyle, radio: Int) {
    Text(reporte.tipo.etiqueta, style = estilo, color = reporte.tipo.foreground,
        modifier = Modifier.clip(RoundedCornerShape(radio.dp)).background(reporte.tipo.background).padding(horizontal = 8.dp, vertical = 4.dp))
}

/** Voto con pulgar y número: «Me gusta» en acento y «No me gusta» en rojo. */
@Composable
internal fun VotoCapsula(tipo: VotoComunidad, activo: Boolean, cantidad: Int, detalle: Boolean, onClick: () -> Unit) {
    val esUtil = tipo == VotoComunidad.UTIL
    val color = if (esUtil) AcentoInterfaz else AppError
    val icono: ImageVector = if (esUtil) (if (activo) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp)
        else (if (activo) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown)
    val borde = if (activo) color.copy(alpha = .35f) else if (detalle) OutlineVariant.copy(alpha = .30f) else Color.Transparent
    Row(
        Modifier.heightIn(min = 44.dp).widthIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (activo) color.copy(alpha = .10f) else SurfaceContainerLow)
            .border(1.dp, borde, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = if (esUtil) L.t("Me gusta", "Like") else L.t("No me gusta", "Dislike")
                stateDescription = L.f("{0} votos", "{0} votes", cantidad.toString())
                selected = activo
                role = Role.Button
            }
            .padding(horizontal = if (detalle) 14.dp else 10.dp, vertical = if (detalle) 9.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (detalle) 6.dp else 5.dp, Alignment.CenterHorizontally)
    ) {
        Icon(icono, null, tint = if (activo) color else OnSurfaceVariant, modifier = Modifier.size(if (detalle) 16.dp else 15.dp))
        Text("$cantidad", style = if (detalle) BodySmMedium else BodySm, color = if (activo) color else OnSurfaceVariant)
    }
}

/** Foto de referencia de la publicación (FotoReporteView de iOS). */
@Composable
internal fun FotoReporte(foto: FotoComunidad, detalle: Boolean, onAmpliar: (() -> Unit)?) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .then(if (onAmpliar != null) Modifier.clickable(onClickLabel = L.t("Abre la foto a pantalla completa", "Opens the photo full screen")) {
                    AppHaptics.impacto(); onAmpliar()
                } else Modifier)
                .semantics(mergeDescendants = true) {
                    contentDescription = L.t("Foto de archivo: ", "Archive photo: ") + foto.lugar
                    stateDescription = foto.descripcionLocalizada
                }
        ) {
            FotoComunidadImagen(asset = foto.asset, ajustar = true,
                modifier = Modifier.fillMaxWidth().height(if (detalle) 240.dp else 180.dp).background(SurfaceContainerLow))
            if (onAmpliar != null) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = .45f)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.OpenInFull, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Outlined.LocationOn, null, tint = OnSurface, modifier = Modifier.size(14.dp))
            Text(foto.lugar, style = BodyXsMedium, color = OnSurface)
        }
        Text(L.t("PUBLICACIÓN DEMO · FOTO DE REFERENCIA", "DEMO POST · REFERENCE PHOTO"),
            style = androidx.compose.ui.text.TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold), color = OnSurfaceVariant)
        Text(foto.atribucion, style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp), color = OnSurfaceVariant)
        if (detalle) {
            Text(L.t("Autor del post ficticio. La foto es de archivo y no documenta un incidente actual. Se conserva el encuadre; las nuevas fotos usan una copia de menor resolución.",
                "Fictional post author. This archive photo does not document a current incident. Framing is preserved; new photos use a lower-resolution copy."),
                style = BodyXs, color = OnSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                EnlaceFoto(L.t("Ver fuente", "View source"), foto.fuente, contexto)
                foto.licenciaURL?.let { EnlaceFoto(L.t("Licencia", "License"), it, contexto) }
            }
        }
    }
}

@Composable
private fun EnlaceFoto(texto: String, url: String, contexto: android.content.Context) {
    Text(texto, style = BodyXsMedium, color = AcentoInterfaz,
        modifier = Modifier.heightIn(min = 32.dp).clickable(role = Role.Button) {
            runCatching { contexto.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
        }.padding(vertical = 6.dp))
}

/** Ocupa el lugar de la publicación que el usuario reportó y ocultó. */
@Composable
internal fun TarjetaOculta(nombre: String, onMostrar: () -> Unit) {
    Row(Modifier.fondoTarjetaComunidad().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.VisibilityOff, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(L.t("Publicación oculta", "Hidden post"), style = BodyMdMedium, color = OnSurface)
                Text(L.t("La reportaste y no se muestra en tu feed.", "You reported it and it's hidden from your feed."), style = BodySm, color = OnSurfaceVariant)
            }
        }
        OutlinedButton(onClick = onMostrar, modifier = Modifier.heightIn(min = 44.dp)
            .semantics { contentDescription = L.t("Mostrar publicación de ", "Show post by ") + nombre }) {
            Text(L.t("Mostrar", "Show"))
        }
    }
}

/** Indica en la tarjeta y en el detalle que el usuario ya la reportó. */
@Composable
internal fun EtiquetaReportada() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Flag, null, tint = AppError, modifier = Modifier.size(16.dp))
        Text(L.t("Reportaste esta publicación", "You reported this post"), style = BodySmMedium, color = AppError)
    }
}

//----Detalle de la publicación (ReporteDetailSheet de iOS)----
// Autor, aviso de reporte, texto completo, foto, votos, comentarios de
// muestra y los que añade el usuario durante la sesión.

/** Comentarios de muestra iguales a los de iOS: misma semilla, mismos textos. */
private fun comentariosMuestra(reporte: ReporteComunidad): List<Triple<String, String, String>> {
    val semilla = reporte.id.toString().uppercase().sumOf { it.code }
    val autores = listOf("Luisa P." to "LP", "Marco T." to "MT", "Diana R." to "DR",
        "Sergio V." to "SV", "Pilar A." to "PA", "César H." to "CH")
    val textos = listOf(
        L.t("Totalmente de acuerdo.", "Totally agree."),
        L.t("Gracias por avisar a tiempo.", "Thanks for the heads-up."),
        L.t("Me pasó igual ayer por la mañana.", "Same thing happened to me yesterday morning."),
        L.t("Justo venía de ahí, horrible.", "I was just there, it was awful."),
        L.t("Buen dato, no lo sabía.", "Good to know, I had no idea."),
        L.t("Hay que tener cuidado ahí siempre.", "We always have to be careful there."),
        L.t("Confirmo, sigue igual.", "Confirmed, still the same.")
    )
    return (0 until reporte.comentarios).map { k ->
        val autor = autores[(semilla + k) % autores.size]
        Triple(autor.first, autor.second, textos[(semilla + k * 2) % textos.size])
    }
}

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
    var confirmarRetiro by remember { mutableStateOf(false) }
    var comentario by remember { mutableStateOf("") }
    val reportes by viewModel.reportes.collectAsState()
    val votos by viewModel.votosComunidad.collectAsState()
    val todos by viewModel.comentarios.collectAsState()
    val agregados = todos[reporte.id].orEmpty()
    val total = reporte.comentarios + agregados.size
    val enviado = reportes[reporte.id]
    val voto = votos[reporte.id]
    val muestra = remember(reporte.id, com.example.rutautpnative.ui.idioma.L.codigo) { comentariosMuestra(reporte) }
    val desplazamiento = androidx.compose.foundation.rememberScrollState()
    val foco = remember { androidx.compose.ui.focus.FocusRequester() }
    val textoGrande = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
    fun enviar() {
        if (viewModel.agregarComentario(reporte.id, comentario)) { AppHaptics.exito(); comentario = "" }
    }
    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppSurface) {
        // Al abrir desde «Comentar», o al añadir un comentario, se baja al
        // final; desde «Comentar» el campo queda listo para escribir.
        LaunchedEffect(total) {
            if (comentarAlAbrir || agregados.isNotEmpty()) { kotlinx.coroutines.delay(150); desplazamiento.animateScrollTo(desplazamiento.maxValue) }
        }
        LaunchedEffect(Unit) { if (comentarAlAbrir) { kotlinx.coroutines.delay(300); runCatching { foco.requestFocus() } } }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(72.dp))
                Text(L.t("Publicación", "Post"), style = HeadlineXs, color = OnSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f).then(com.example.rutautpnative.ui.components.recordarFocoDeTitulo()))
                TextButton(onClick = onCerrar, modifier = Modifier.semantics { contentDescription = L.t("Cerrar publicación", "Close post") }) {
                    Text(L.t("Cerrar", "Close"), style = BodyMdMedium, color = AcentoInterfaz)
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(desplazamiento).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Autor: con letra grande, el tipo baja bajo el nombre.
                val autor: @Composable () -> Unit = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(reporte.avatarColor), contentAlignment = Alignment.Center) {
                            Text(reporte.iniciales, style = HeadlineSm, color = reporte.avatarForeground)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(reporte.nombre, style = HeadlineSm, color = OnSurface)
                            Text(reporte.tiempoLocalizado, style = LabelCapsSm, color = OnSurfaceVariant)
                        }
                    }
                }
                val cabecera = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }
                if (textoGrande) Column(cabecera, verticalArrangement = Arrangement.spacedBy(10.dp)) { autor(); EtiquetaTipo(reporte, LabelCapsMd, 6) }
                else Row(cabecera, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { autor() }
                    EtiquetaTipo(reporte, LabelCapsMd, 6)
                }
                enviado?.let { r ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppError.copy(alpha = .08f))
                        .semantics(mergeDescendants = true) {}.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EtiquetaReportada()
                        Text(L.f("Motivo: {0}", "Reason: {0}", r.motivo.titulo), style = BodySm, color = OnSurfaceVariant)
                        if (r.detalle.isNotEmpty()) Text(r.detalle, style = BodySm, color = OnSurfaceVariant)
                    }
                }
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(reporte.cuerpoLocalizado, style = BodyLg, color = OnSurface)
                }
                reporte.foto?.let { FotoReporte(it, detalle = true) { visor = true } }
                // Votos y reporte; si no caben en una fila, el reporte baja.
                val votar: (VotoComunidad) -> Unit = { AppHaptics.seleccion(); viewModel.votar(reporte.id, it) }
                val botonReportar: @Composable () -> Unit = {
                    BotonReportarPublicacion(enviado != null) { if (enviado != null) confirmarRetiro = true else reportar = true }
                }
                if (textoGrande) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VotoCapsula(VotoComunidad.UTIL, voto == VotoComunidad.UTIL, utiles, detalle = true) { votar(VotoComunidad.UTIL) }
                        VotoCapsula(VotoComunidad.NO_UTIL, voto == VotoComunidad.NO_UTIL, noUtiles, detalle = true) { votar(VotoComunidad.NO_UTIL) }
                    }
                    botonReportar()
                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VotoCapsula(VotoComunidad.UTIL, voto == VotoComunidad.UTIL, utiles, detalle = true) { votar(VotoComunidad.UTIL) }
                    VotoCapsula(VotoComunidad.NO_UTIL, voto == VotoComunidad.NO_UTIL, noUtiles, detalle = true) { votar(VotoComunidad.NO_UTIL) }
                    Spacer(Modifier.weight(1f))
                    botonReportar()
                }
                HorizontalDivider(color = OutlineVariant.copy(alpha = .45f))
                Text(L.f("COMENTARIOS ({0})", "COMMENTS ({0})", total.toString()), style = LabelCapsMd, color = OnSurfaceVariant,
                    modifier = Modifier.semantics { heading() })
                if (total == 0) Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.ChatBubbleOutline, null, tint = OnSurfaceVariant.copy(alpha = .5f), modifier = Modifier.size(18.dp))
                    Text(L.t("Aún no hay comentarios. Sé el primero en comentar.", "No comments yet. Be the first to comment."), style = BodySm, color = OnSurfaceVariant)
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    muestra.forEach { (nombre, iniciales, texto) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceContainerLow)
                            .semantics(mergeDescendants = true) {}.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(SurfaceContainerHigh), contentAlignment = Alignment.Center) {
                                Text(iniciales, style = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = OnSurfaceVariant)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(nombre, style = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = OnSurface)
                                Text(texto, style = BodySm, color = OnSurfaceVariant)
                            }
                        }
                    }
                }
                agregados.forEach { texto ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SurfaceContainerLow)
                        .semantics(mergeDescendants = true) {}.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(L.t("Tú", "You"), style = BodySmMedium, color = OnSurface)
                        androidx.compose.foundation.text.selection.SelectionContainer { Text(texto, style = BodySm, color = OnSurface) }
                    }
                }
                Text(L.t("Los comentarios se conservan durante esta sesión de demostración.", "Comments are kept for this demo session."),
                    style = BodyXs, color = OnSurfaceVariant)
            }
            // Campo para comentar, siempre visible sobre el teclado.
            Row(Modifier.fillMaxWidth().background(AppSurface).navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(comentario, { comentario = it.take(300) }, modifier = Modifier.weight(1f).focusRequester(foco),
                    placeholder = { Text(L.t("Tu comentario…", "Your comment…")) }, textStyle = BodyMd, maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send,
                        capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { enviar() }),
                    colors = TextFieldDefaults.colors(focusedContainerColor = SurfaceContainerLow, unfocusedContainerColor = SurfaceContainerLow,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                val puedeEnviar = comentario.isNotBlank()
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (puedeEnviar) PrimaryFill else PrimaryFill.copy(alpha = .4f))
                    .clickable(enabled = puedeEnviar, role = Role.Button) { enviar() }
                    .semantics { contentDescription = L.t("Añadir comentario", "Add comment") }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, tint = OnPrimaryFill, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    if (visor) reporte.foto?.let { foto -> VisorFotoComunidad(foto) { visor = false } }
    // Una publicación oculta ya no está en el feed: se vuelve a él.
    if (reportar) FlujoReportePublicacion(reporte, viewModel, onCerrar = { reportar = false }) { oculta -> if (oculta) onCerrar() }
    if (confirmarRetiro) DialogoRetirarReporte(onRetirar = { viewModel.retirarReporte(reporte.id); AppHaptics.seleccion() }, onCerrar = { confirmarRetiro = false })
}

/** «Reportar» o «Reportada» en cápsula, como en el detalle de iOS. */
@Composable
private fun BotonReportarPublicacion(reportada: Boolean, onClick: () -> Unit) {
    val color = if (reportada) AppError else OnSurfaceVariant
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape)
            .background(if (reportada) AppError.copy(alpha = .10f) else SurfaceContainerLow)
            .border(1.dp, if (reportada) AppError.copy(alpha = .35f) else OutlineVariant.copy(alpha = .30f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = L.t("Reportar publicación", "Report post")
                if (reportada) stateDescription = L.t("Reportada", "Reported")
                role = Role.Button
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(if (reportada) Icons.Filled.Flag else Icons.Outlined.Flag, null, tint = color, modifier = Modifier.size(16.dp))
        Text(if (reportada) L.t("Reportada", "Reported") else L.t("Reportar", "Report"), style = BodySmMedium, color = color)
    }
}
