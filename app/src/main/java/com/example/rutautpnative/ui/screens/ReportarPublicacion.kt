package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.model.ReporteComunidad
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Reporte de publicaciones y visor de fotos de Comunidad (206cc2d de iOS)----
// Las publicaciones son de demostración y no hay servidor de moderación: el
// reporte vive en SeguridadViewModel durante la sesión, como los votos, y la
// interfaz lo dice expresamente.

enum class MotivoReportePublicacion {
    FALSA, DERECHOS, OFENSIVA, DATOS_PERSONALES, SPAM, OTRO;

    val titulo: String
        get() = when (this) {
            FALSA -> L.t("Información falsa o engañosa", "False or misleading information")
            DERECHOS -> L.t("Infringe derechos de autor o de imagen", "Infringes copyright or image rights")
            OFENSIVA -> L.t("Lenguaje ofensivo o acoso", "Offensive language or harassment")
            DATOS_PERSONALES -> L.t("Expone datos personales", "Exposes personal information")
            SPAM -> L.t("Spam o publicidad", "Spam or advertising")
            OTRO -> L.t("Otro motivo", "Another reason")
        }
    val detalle: String
        get() = when (this) {
            FALSA -> L.t("El incidente no ocurrió, ya terminó o la ubicación es incorrecta.", "The incident didn't happen, is over or the location is wrong.")
            DERECHOS -> L.t("Usa una foto o un texto ajeno sin permiso, o muestra a alguien sin su consentimiento.",
                "Uses someone else's photo or text without permission, or shows someone without consent.")
            OFENSIVA -> L.t("Insulta, amenaza o discrimina a una persona o a un grupo.", "Insults, threatens or discriminates against a person or group.")
            DATOS_PERSONALES -> L.t("Muestra placas, teléfonos, direcciones o rostros identificables.",
                "Shows license plates, phone numbers, addresses or identifiable faces.")
            SPAM -> L.t("Promociona productos o repite el mismo mensaje.", "Promotes products or repeats the same message.")
            OTRO -> L.t("Cuéntanos qué ocurre en los detalles.", "Tell us what's wrong in the details.")
        }
    val icono: ImageVector
        get() = when (this) {
            FALSA -> Icons.Filled.WarningAmber
            DERECHOS -> Icons.Filled.Copyright
            OFENSIVA -> Icons.Filled.FrontHand
            DATOS_PERSONALES -> Icons.Filled.PersonOff
            SPAM -> Icons.Filled.Campaign
            OTRO -> Icons.Filled.MoreHoriz
        }
}

/// Reporte hecho por el usuario sobre una publicación.
data class ReportePublicacion(val motivo: MotivoReportePublicacion, val detalle: String, val fechaMs: Long)

private const val LIMITE_DETALLE = 300

/// Hoja de reporte y, al enviarlo, la confirmación. La comparten la tarjeta
/// del feed y el detalle. `alTerminar` recibe si la publicación quedó oculta.
@Composable
internal fun FlujoReportePublicacion(
    reporte: ReporteComunidad,
    viewModel: SeguridadViewModel,
    onCerrar: () -> Unit,
    alTerminar: (Boolean) -> Unit = {}
) {
    var enviado by remember { mutableStateOf<Boolean?>(null) }
    val oculta = enviado
    if (oculta == null) {
        ReportarPublicacionSheet(reporte, onCancelar = onCerrar) { nuevo, ocultar ->
            viewModel.reportar(reporte.id, nuevo, ocultar)
            enviado = ocultar
        }
    } else {
        AlertDialog(
            onDismissRequest = { onCerrar(); alTerminar(oculta) },
            title = { Text(L.t("Gracias por reportar", "Thanks for reporting")) },
            text = {
                Text(
                    if (oculta) L.t("Ocultamos la publicación de tu feed. En esta versión de prueba el reporte no se envía a moderación.",
                        "We hid the post from your feed. In this trial version the report isn't sent for moderation.")
                    else L.t("Marcamos la publicación como reportada. En esta versión de prueba el reporte no se envía a moderación.",
                        "We marked the post as reported. In this trial version the report isn't sent for moderation.")
                )
            },
            confirmButton = { TextButton(onClick = { onCerrar(); alTerminar(oculta) }) { Text(L.t("Listo", "Done")) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportarPublicacionSheet(
    reporte: ReporteComunidad,
    onCancelar: () -> Unit,
    enviar: (ReportePublicacion, Boolean) -> Unit
) {
    var motivo by remember { mutableStateOf<MotivoReportePublicacion?>(null) }
    var detalle by remember { mutableStateOf("") }
    var ocultar by remember { mutableStateOf(true) }
    val detalleLimpio = detalle.trim()
    // «Otro motivo» necesita una explicación; los demás la aceptan opcional.
    val puedeEnviar = motivo != null && (motivo != MotivoReportePublicacion.OTRO || detalleLimpio.isNotEmpty())
    // Con algo escrito o elegido, deslizar no descarta el reporte.
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = {
        it != SheetValue.Hidden || (motivo == null && detalleLimpio.isEmpty())
    })
    ModalBottomSheet(onDismissRequest = onCancelar, sheetState = estado, containerColor = AppBackground) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel")) }
            Text(L.t("Reportar publicación", "Report post"), style = HeadlineBody, color = OnSurface,
                modifier = Modifier.weight(1f).semantics { heading() }, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            TextButton(
                onClick = { motivo?.let { if (puedeEnviar) enviar(ReportePublicacion(it, detalleLimpio, System.currentTimeMillis()), ocultar) } },
                enabled = puedeEnviar,
                modifier = Modifier.semantics {
                    if (!puedeEnviar) stateDescription = L.t("Elige un motivo para poder enviar", "Choose a reason to send")
                }
            ) { Text(L.t("Enviar", "Send")) }
        }
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.9f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Resumen de la publicación.
            Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp).clearAndSetSemantics {
                        contentDescription = L.t("Publicación de ", "Post by ") + reporte.nombre
                        stateDescription = reporte.cuerpoLocalizado
                    },
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(reporte.avatarColor), contentAlignment = Alignment.Center) {
                        Text(reporte.iniciales, style = LabelCapsSm, color = reporte.avatarForeground)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(reporte.nombre, style = BodyMdMedium, color = OnSurface)
                        Text(reporte.cuerpoLocalizado, style = BodySm, color = OnSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            EncabezadoGrupo(L.t("¿Por qué la reportas?", "Why are you reporting it?"))
            Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada) {
                Column(Modifier.selectableGroup()) {
                    MotivoReportePublicacion.entries.forEachIndexed { i, opcion ->
                        if (i > 0) HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 52.dp))
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .selectable(selected = motivo == opcion, role = Role.RadioButton) { motivo = opcion }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(opcion.icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(opcion.titulo, style = BodyMd, color = OnSurface)
                                Text(opcion.detalle, style = BodyXs, color = OnSurfaceVariant)
                            }
                            if (motivo == opcion) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            EncabezadoGrupo(L.t("Detalles", "Details"))
            OutlinedTextField(
                detalle, { detalle = it.take(LIMITE_DETALLE) },
                placeholder = {
                    Text(if (motivo == MotivoReportePublicacion.OTRO) L.t("Explica el motivo", "Explain the reason")
                    else L.t("Añade detalles (opcional)", "Add details (optional)"))
                },
                minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth()
            )
            Text(L.f("{0} de {1} caracteres", "{0} of {1} characters", detalle.length.toString(), LIMITE_DETALLE.toString()),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .toggleableFila(ocultar) { ocultar = it }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(L.t("Ocultar en mi feed", "Hide from my feed"), style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                    Switch(checked = ocultar, onCheckedChange = null)
                }
            }
            Text(
                L.t("El autor no sabrá quién la reportó. En esta versión de prueba el reporte se guarda solo en este teléfono durante la sesión y no se envía a moderación.",
                    "The author won't know who reported it. In this trial version the report is kept only on this phone for the session and isn't sent for moderation."),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

private fun Modifier.toggleableFila(valor: Boolean, cambiar: (Boolean) -> Unit): Modifier =
    this.toggleable(value = valor, role = Role.Switch, onValueChange = cambiar)

@Composable
private fun EncabezadoGrupo(texto: String) {
    Text(texto.uppercase(), style = LabelCapsSm, color = OnSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp).semantics { heading() })
}

/// «Reportada»: etiqueta de una publicación que el usuario ya reportó.
@Composable
internal fun EtiquetaReportada() {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceContainerHigh).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Filled.Flag, null, tint = OnSurfaceVariant, modifier = Modifier.size(12.dp))
        Text(L.t("Reportada", "Reported"), style = LabelCapsSm, color = OnSurfaceVariant)
    }
}

/// Lugar de una publicación oculta en el feed: se puede volver a mostrar.
@Composable
internal fun TarjetaOculta(onMostrar: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = SurfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.VisibilityOff, null, tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(L.t("Publicación oculta", "Post hidden"), style = BodyMdMedium, color = OnSurface)
                Text(L.t("La reportaste y no se muestra en tu feed.", "You reported it and it's hidden from your feed."), style = BodyXs, color = OnSurfaceVariant)
            }
            TextButton(onClick = onMostrar) { Text(L.t("Mostrar", "Show")) }
        }
    }
}

/// Foto de una publicación a pantalla completa: se amplía con dos dedos o con
/// doble toque. Las acciones de TalkBack permiten ampliar sin gestos.
@Composable
internal fun VisorFotoComunidad(foto: com.example.rutautpnative.model.FotoComunidad, onCerrar: () -> Unit) {
    var escala by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }
    val transformacion = rememberTransformableState { zoom, pan, _ ->
        escala = (escala * zoom).coerceIn(1f, 5f)
        desplazamiento = if (escala == 1f) Offset.Zero else desplazamiento + pan
    }
    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(foto.lugar, style = BodyMdMedium, color = Color.White, modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 2)
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close"), color = Color.White) }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (escala > 1f) { escala = 1f; desplazamiento = Offset.Zero } else escala = 2.5f
                        })
                    }
                    .transformable(transformacion)
                    .semantics {
                        contentDescription = foto.descripcionLocalizada
                        stateDescription = L.f("Ampliación {0} %", "Zoom {0} %", (escala * 100).toInt().toString())
                        customActions = listOf(
                            CustomAccessibilityAction(L.t("Ampliar", "Zoom in")) { escala = (escala + 1f).coerceAtMost(5f); true },
                            CustomAccessibilityAction(L.t("Reducir", "Zoom out")) {
                                escala = (escala - 1f).coerceAtLeast(1f); if (escala == 1f) desplazamiento = Offset.Zero; true
                            }
                        )
                    }
            ) {
                FotoComunidadImagen(
                    foto.asset,
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = escala; scaleY = escala
                        translationX = desplazamiento.x; translationY = desplazamiento.y
                    },
                    ajustar = true
                )
            }
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(foto.descripcionLocalizada, style = BodySm, color = Color.White)
                Text(foto.atribucion, style = BodyXs, color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}
