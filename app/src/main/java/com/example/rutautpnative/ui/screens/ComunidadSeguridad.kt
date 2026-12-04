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
